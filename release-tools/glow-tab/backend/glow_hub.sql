CREATE OR REPLACE FUNCTION public.glow_friends_public_skins_v1(token_digest text, action text, data jsonb, registration_bucket text, verified_uuid uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  owner_account constant uuid := '4376fc4d-7b6e-4861-96a9-6ed617c157a8';
  owner_payload boolean := coalesce(data->>'minecraft_uuid' = owner_account::text
    and lower(data->>'name') = 'away23', false);
  owner_request boolean := owner_payload and coalesce(data->'owner_check' = 'true'::jsonb, false);
  owner_model boolean := coalesce(data->>'skin' in ('gloria', 'the_boiled_one'), false);
  result jsonb;
  profile_id uuid;
  requested_code text;
  requester_profile uuid;
  previous_invite timestamptz;
  owner_uuid uuid;
  chosen_owner_skin text;
  try_proof boolean := false;
  skins jsonb := '[]'::jsonb;
  friends jsonb;
  cutoff timestamptz := statement_timestamp() - interval '70 seconds';
begin
  if action = 'request_name' then
    if coalesce(data->>'id', '') !~ '^[A-Za-z0-9_]{3,16}$' then
      return '{"error":"invalid_code"}'::jsonb;
    end if;
    select p.id, p.last_invite into requester_profile, previous_invite
      from glow_social.profiles p
      join glow_social.account_links a on a.profile_id = p.id
      where p.token_hash = token_digest
        and not exists (select 1 from glow_social.blocked_accounts b
          where b.minecraft_uuid = a.minecraft_uuid or lower(b.player_name) = lower(a.minecraft_name))
      for update of p;
    if requester_profile is null then return '{"error":"invalid_session"}'::jsonb; end if;
    if previous_invite > statement_timestamp() - interval '3 seconds' then
      return '{"error":"too_fast"}'::jsonb;
    end if;
    select case when count(*) = 1 then min(p.invite_code) end into requested_code
      from glow_social.account_links a join glow_social.profiles p on p.id = a.profile_id
      where lower(a.minecraft_name) = lower(data->>'id') and p.id <> requester_profile
        and not exists (select 1 from glow_social.blocked_accounts b
          where b.minecraft_uuid = a.minecraft_uuid or lower(b.player_name) = lower(a.minecraft_name));
    if requested_code is null then
      update glow_social.profiles set last_invite = statement_timestamp() where id = requester_profile;
      return '{"error":"invalid_code"}'::jsonb;
    end if;
    action := 'request';
    data := jsonb_build_object('code', requested_code);
  end if;

  result := public.glow_friends_v1(token_digest, action,
    case when owner_model then data || '{"skin_share":false}'::jsonb else data end, registration_bucket);
  if result ? 'error' then return result; end if;

  select id, verified_skin_uuid into profile_id, owner_uuid
    from glow_social.profiles where token_hash = token_digest;

  if action in ('register', 'sync') then
    if owner_payload and owner_model and data->'skin_share' = 'true'::jsonb and owner_uuid = owner_account then
      chosen_owner_skin := data->>'skin';
    end if;
    update glow_social.profiles set
      verified_skin_uuid = case when minecraft_uuid = verified_uuid
        or (owner_request and verified_uuid = owner_account) then verified_uuid else verified_skin_uuid end,
      share_skin_public = coalesce(data->'skin_public' = 'true'::jsonb and shared_skin is not null
        and (minecraft_uuid = verified_uuid or minecraft_uuid = verified_skin_uuid), false),
      shared_owner_skin = chosen_owner_skin,
      share_owner_skin_public = coalesce(chosen_owner_skin is not null and data->'skin_public' = 'true'::jsonb, false)
      where id = profile_id returning verified_skin_uuid into owner_uuid;

    if verified_uuid is null and (owner_request or data->'skin_public' = 'true'::jsonb)
      and data->>'skin_proof' ~ '^[0-9a-f]{32}$' then
      update glow_social.profiles set last_skin_proof = statement_timestamp()
        where id = profile_id and last_skin_proof < statement_timestamp() - interval '30 seconds'
          and ((owner_request and verified_skin_uuid is distinct from owner_account)
            or (minecraft_uuid is not null and verified_skin_uuid is distinct from minecraft_uuid
              and shared_skin is not null));
      try_proof := found;
    end if;
  elsif action = 'disconnect' then
    update glow_social.profiles set share_skin_public = false, shared_owner_skin = null,
      share_owner_skin_public = false where id = profile_id;
  end if;

  select coalesce(jsonb_agg(case when p.id is null then e.entry else e.entry || jsonb_build_object(
    'skin', p.shared_owner_skin, 'minecraft_uuid', owner_account) end order by e.ord), '[]'::jsonb)
    into friends
    from jsonb_array_elements(result->'entries') with ordinality as e(entry,ord)
    left join glow_social.profiles p on p.id::text = e.entry->>'id' and e.entry->>'state' = 'friend'
      and p.verified_skin_uuid = owner_account and lower(p.player_name) = 'away23'
      and p.shared_owner_skin is not null and p.heartbeat > cutoff;

  if action in ('register', 'sync') and (case when jsonb_typeof(data->'skin_lookup') = 'array'
    then jsonb_array_length(data->'skin_lookup') else 0 end) between 1 and 80 then
    with requested as (
      select distinct case when value ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
        then value::uuid end as minecraft_uuid
      from jsonb_array_elements_text(data->'skin_lookup')
    ), eligible as (
      select p.id, p.minecraft_uuid, p.player_name, p.shared_skin as skin, p.heartbeat
        from glow_social.profiles p join requested r on r.minecraft_uuid = p.minecraft_uuid
        where p.share_skin_public and p.minecraft_uuid = p.verified_skin_uuid and p.shared_skin is not null
      union all
      select p.id, owner_account, p.player_name, p.shared_owner_skin, p.heartbeat
        from glow_social.profiles p join requested r on r.minecraft_uuid = owner_account
        where p.share_owner_skin_public and p.verified_skin_uuid = owner_account
          and lower(p.player_name) = 'away23' and p.shared_owner_skin is not null
    ), visible as (
      select distinct on (minecraft_uuid) minecraft_uuid, player_name, skin
        from eligible where id <> profile_id and heartbeat > cutoff
        order by minecraft_uuid, heartbeat desc, id
    )
    select coalesce(jsonb_agg(jsonb_build_object('minecraft_uuid', minecraft_uuid, 'name', player_name,
      'skin', skin)), '[]'::jsonb) into skins from visible;
  end if;

  return result || jsonb_build_object('entries', friends, 'verified_skin_uuid', owner_uuid,
    'public_skins', skins, 'try_skin_proof', try_proof);
end;
$function$;

CREATE OR REPLACE FUNCTION public.glow_clips_v1(token_digest text, action text, clip_id uuid DEFAULT NULL::uuid, audience_value text DEFAULT NULL::text, own_only boolean DEFAULT false)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  viewer uuid;
  entry glow_social.clips%rowtype;
  can_view boolean;
  items jsonb;
  is_premium boolean;
begin
  select id into viewer
    from glow_social.profiles where token_hash = token_digest;
  if viewer is null then return '{"error":"invalid_session"}'; end if;

  if action in ('status', 'list', 'reserve') then
    select exists (
      select 1 from glow_social.account_links a
      join glow_social.account_entitlements e on e.minecraft_uuid = a.minecraft_uuid
      where a.profile_id = viewer and e.premium and e.revoked_at is null
        and not exists (
          select 1 from glow_social.blocked_accounts blocked
          where blocked.minecraft_uuid = a.minecraft_uuid
             or lower(blocked.player_name) = lower(a.minecraft_name)
        )
    ) into is_premium;
  end if;

  if action in ('status', 'list') then

    if action = 'status' then return jsonb_build_object('premium', is_premium); end if;

    select coalesce(jsonb_agg(jsonb_build_object('id', c.id, 'author', '???',
        'audience', c.audience, 'created_at', c.created_at, 'mine', c.owner_id = viewer,
        'deleting', c.state = 'deleting') order by c.created_at desc, c.id), '[]'::jsonb)
      into items from (
        select cl.* from glow_social.clips cl
        where (cl.state = 'ready' or (own_only and cl.owner_id = viewer and cl.state = 'deleting'))
          and (not own_only or cl.owner_id = viewer)
          and (cl.audience = 'everyone' or cl.owner_id = viewer or exists (
            select 1 from glow_social.links l where l.accepted
              and l.a = least(viewer, cl.owner_id) and l.b = greatest(viewer, cl.owner_id)
          ))
        order by cl.created_at desc, cl.id limit 50
      ) c;
    return jsonb_build_object('premium', is_premium, 'clips', items);
  end if;

  if action = 'reserve' then
    if not is_premium then return '{"error":"premium_required"}'; end if;
    if audience_value is null or audience_value not in ('friends', 'everyone') then
      return '{"error":"invalid_audience"}';
    end if;
    perform pg_advisory_xact_lock(hashtextextended('glow_clips_upload_quota', 0));
    if (select count(*) from glow_social.clips where owner_id = viewer) >= 8 then
      return '{"error":"profile_limit"}';
    end if;
    if (select count(*) from glow_social.clips) >= 120 then return '{"error":"storage_limit"}'; end if;
    insert into glow_social.clips (owner_id, audience) values (viewer, audience_value) returning * into entry;
    return jsonb_build_object('id', entry.id);
  end if;

  select * into entry from glow_social.clips where id = clip_id;
  if not found then return '{"error":"not_found"}'; end if;

  if action in ('play', 'report') then
    can_view := entry.state = 'ready' and (entry.owner_id = viewer or entry.audience = 'everyone'
      or exists (select 1 from glow_social.links l where l.accepted
          and l.a = least(viewer, entry.owner_id) and l.b = greatest(viewer, entry.owner_id)));
    if not can_view then return '{"error":"not_found"}'; end if;
    if action = 'report' then
      if entry.owner_id = viewer then return '{"error":"invalid_request"}'; end if;
      insert into glow_social.clip_reports (clip_id, reporter_id) values (entry.id, viewer) on conflict do nothing;
    end if;
    return jsonb_build_object('id', entry.id);
  end if;

  if entry.owner_id <> viewer then return '{"error":"not_found"}'; end if;
  if action = 'ready' and entry.state = 'pending' then
    update glow_social.clips set state = 'ready' where id = entry.id and state = 'pending';
  elsif action = 'abort' and entry.state = 'pending' then
    delete from glow_social.clips where id = entry.id and state = 'pending';
  elsif action = 'audience' and entry.state = 'ready' then
    if audience_value is null or audience_value not in ('friends', 'everyone') then
      return '{"error":"invalid_audience"}';
    end if;
    update glow_social.clips set audience = audience_value where id = entry.id and state = 'ready';
  elsif action = 'delete_start' then
    update glow_social.clips set state = 'deleting' where id = entry.id and state in ('ready', 'deleting');
  elsif action = 'delete_finish' and entry.state = 'deleting' then
    delete from glow_social.clips where id = entry.id and state = 'deleting';
  else
    return '{"error":"invalid_request"}';
  end if;
  return jsonb_build_object('id', entry.id);
end;
$function$;

alter table glow_social.tab_badges
  add column if not exists name_styles text[] not null default array[]::text[];

create or replace function glow_social.tab_badges_v3(
  token_digest text, player_ids uuid[], sharing boolean, playing boolean, default_on boolean, styles text[]
) returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  base jsonb;
  caller uuid;
  visible_styles jsonb;
begin
  base := glow_social.tab_badges_v2(token_digest, player_ids, sharing, playing, default_on);
  if styles is not null and cardinality(styles) <= 3
     and styles <@ array['AURORA','RAINBOW','GOLD','EMBER','SHIMMER','PULSE','BOLD','SLANTED']::text[]
     and base->'linked' = 'true'::jsonb then
    select a.minecraft_uuid into caller
      from glow_social.profiles p join glow_social.account_links a on a.profile_id = p.id
      join glow_social.account_entitlements e on e.minecraft_uuid = a.minecraft_uuid
      where p.token_hash = token_digest and e.premium and e.revoked_at is null;
    if caller is not null then
      update glow_social.tab_badges set name_styles = styles where minecraft_uuid = caller;
    end if;
  end if;

  select coalesce(jsonb_object_agg(t.minecraft_uuid::text, t.name_styles), '{}'::jsonb)
    into visible_styles
    from glow_social.tab_badges t
    join glow_social.account_entitlements e on e.minecraft_uuid = t.minecraft_uuid
    where t.minecraft_uuid = any(player_ids) and e.premium and e.revoked_at is null
      and (base->'badges') ? t.minecraft_uuid::text and cardinality(t.name_styles) > 0;
  return base || jsonb_build_object('name_styles', visible_styles);
end;
$$;

create or replace function public.glow_tab_badges_v3(
  token_digest text, player_ids uuid[], sharing boolean, playing boolean, default_on boolean, styles text[]
) returns jsonb language sql security invoker set search_path = '' as $$
  select glow_social.tab_badges_v3(token_digest, player_ids, sharing, playing, default_on, styles)
$$;
revoke all on function glow_social.tab_badges_v3(text, uuid[], boolean, boolean, boolean, text[]) from public, anon, authenticated;
revoke all on function public.glow_tab_badges_v3(text, uuid[], boolean, boolean, boolean, text[]) from public, anon, authenticated;
grant execute on function glow_social.tab_badges_v3(text, uuid[], boolean, boolean, boolean, text[]) to service_role;
grant execute on function public.glow_tab_badges_v3(text, uuid[], boolean, boolean, boolean, text[]) to service_role;
