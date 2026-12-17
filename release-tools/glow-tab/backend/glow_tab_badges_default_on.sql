create function glow_social.tab_badges_v2(
    token_digest text, player_ids uuid[], sharing boolean, playing boolean, default_on boolean
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_uuid uuid;
    opted_in boolean := false;
    badges jsonb;
    owners jsonb;
    owner_uuid constant uuid := '4376fc4d-7b6e-4861-96a9-6ed617c157a8';
begin
    if coalesce(cardinality(player_ids), 0) > 80 then
        raise exception 'Too many player IDs';
    end if;

    if token_digest is not null then
        select a.minecraft_uuid into caller_uuid
        from glow_social.profiles p
        join glow_social.account_links a on a.profile_id = p.id
        left join glow_social.account_entitlements e on e.minecraft_uuid = a.minecraft_uuid
        where p.token_hash = token_digest
          and e.revoked_at is null
          and not exists (
              select 1 from glow_social.blocked_accounts b
              where b.minecraft_uuid = a.minecraft_uuid
                 or lower(b.player_name) = lower(a.minecraft_name)
          );
    end if;

    if caller_uuid is not null then
        if sharing is not null then
            insert into glow_social.tab_badges (minecraft_uuid, enabled, seen_at)
            values (caller_uuid, sharing, case when sharing and playing then now() end)
            on conflict (minecraft_uuid) do update
            set enabled = excluded.enabled, seen_at = excluded.seen_at;
        elsif coalesce(default_on, false) then
            insert into glow_social.tab_badges (minecraft_uuid, enabled, seen_at)
            values (caller_uuid, true, case when playing then now() end)
            on conflict (minecraft_uuid) do update
            set seen_at = excluded.seen_at
            where glow_social.tab_badges.enabled and playing;
        elsif playing then
            update glow_social.tab_badges
            set seen_at = now()
            where minecraft_uuid = caller_uuid and enabled;
        end if;

        select enabled into opted_in
        from glow_social.tab_badges
        where minecraft_uuid = caller_uuid;
    end if;

    select jsonb_object_agg(t.minecraft_uuid::text, case
               when o.minecraft_uuid is not null and e.premium then 'premium_og'
               when o.minecraft_uuid is not null then 'og'
               when e.premium then 'premium'
               else 'standard'
           end),
           jsonb_agg(t.minecraft_uuid::text) filter (where t.minecraft_uuid = owner_uuid)
           into badges, owners
    from glow_social.tab_badges t
    left join glow_social.og_members o on o.minecraft_uuid = t.minecraft_uuid
    left join glow_social.account_entitlements e on e.minecraft_uuid = t.minecraft_uuid
    where t.minecraft_uuid = any(player_ids)
      and t.enabled and t.seen_at >= now() - interval '42 seconds'
      and e.revoked_at is null
      and exists (
          select 1 from glow_social.account_links a
          where a.minecraft_uuid = t.minecraft_uuid and not exists (
              select 1 from glow_social.blocked_accounts b
              where b.minecraft_uuid = a.minecraft_uuid
                 or lower(b.player_name) = lower(a.minecraft_name)
          )
      );

    return jsonb_build_object(
        'linked', caller_uuid is not null,
        'sharing', coalesce(opted_in, false),
        'badges', coalesce(badges, '{}'::jsonb),
        'owners', coalesce(owners, '[]'::jsonb)
    );
end;
$$;

revoke all on function glow_social.tab_badges_v2(text, uuid[], boolean, boolean, boolean)
from public, anon, authenticated;
grant execute on function glow_social.tab_badges_v2(text, uuid[], boolean, boolean, boolean)
to service_role;

create function public.glow_tab_badges_v2(
    token_digest text, player_ids uuid[], sharing boolean, playing boolean, default_on boolean
)
returns jsonb
language sql
security invoker
set search_path = ''
as $$
    select glow_social.tab_badges_v2(token_digest, player_ids, sharing, playing, default_on)
$$;

revoke all on function public.glow_tab_badges_v2(text, uuid[], boolean, boolean, boolean)
from public, anon, authenticated;
grant execute on function public.glow_tab_badges_v2(text, uuid[], boolean, boolean, boolean)
to service_role;

create or replace function glow_social.tab_badges_v1(
    token_digest text, player_ids uuid[], sharing boolean, playing boolean
)
returns jsonb
language sql
security definer
set search_path = ''
as $$
    select glow_social.tab_badges_v2(token_digest, player_ids, sharing, playing, false)
$$;
