package eu.away.tab.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class StaffRosterWire {
    public static final String CHANNEL = "glow_tab:staff_roster";
    public static final int MAX_STAFF = 64;
    public static final int MAX_EVENTS = 8;
    public static final int MAX_BYTES = 4096;
    private static final int VERSION = 1;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    public enum Role {
        OWNER("Owner"), ADMIN("Admin"), MODERATOR("Mod"), HELPER("Helper"), STAFF("Staff");

        public final String label;
        public final String permission;

        Role(String label) {
            this.label = label;
            this.permission = "glowstaffbridge.publish." + name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Change { JOINED, LEFT }
    public record Member(String name, Role role) {}
    public record Event(Member member, Change change) {}
    public record Snapshot(boolean available, List<Member> roster, List<Event> events) {
        public Snapshot {
            roster = List.copyOf(roster);
            events = List.copyOf(events);
        }
    }

    public static final Snapshot UNAVAILABLE = new Snapshot(false, List.of(), List.of());

    private StaffRosterWire() {}

    public static byte[] encode(Snapshot snapshot) throws IOException {
        if (snapshot.roster().size() > MAX_STAFF || snapshot.events().size() > MAX_EVENTS
                || !snapshot.available() && (!snapshot.roster().isEmpty() || !snapshot.events().isEmpty())) {
            throw new IOException("Invalid staff roster sizes");
        }
        var result = new ByteArrayOutputStream();
        try (var data = new DataOutputStream(result)) {
            data.writeByte(VERSION);
            data.writeBoolean(snapshot.available());
            data.writeByte(snapshot.roster().size());
            for (var member : snapshot.roster()) writeMember(data, member);
            data.writeByte(snapshot.events().size());
            for (var event : snapshot.events()) {
                data.writeByte(event.change().ordinal());
                writeMember(data, event.member());
            }
        }
        return result.toByteArray();
    }

    public static Snapshot decode(byte[] payload) throws IOException {
        if (payload.length > MAX_BYTES) throw new IOException("Staff roster packet too large");
        try (var data = new DataInputStream(new ByteArrayInputStream(payload))) {
            if (data.readUnsignedByte() != VERSION) throw new IOException("Unknown staff roster version");
            boolean available = data.readBoolean();
            int size = data.readUnsignedByte();
            if (size > MAX_STAFF || !available && size != 0) throw new IOException("Invalid staff count");
            var roster = new ArrayList<Member>(size);
            for (int i = 0; i < size; i++) roster.add(readMember(data));
            int eventCount = data.readUnsignedByte();
            if (eventCount > MAX_EVENTS || !available && eventCount != 0) throw new IOException("Invalid staff event count");
            var events = new ArrayList<Event>(eventCount);
            for (int i = 0; i < eventCount; i++) {
                int change = data.readUnsignedByte();
                if (change >= Change.values().length) throw new IOException("Invalid staff event");
                events.add(new Event(readMember(data), Change.values()[change]));
            }
            if (data.read() != -1) throw new IOException("Unexpected staff roster fields");
            return new Snapshot(available, roster, events);
        }
    }

    private static void writeMember(DataOutputStream data, Member member) throws IOException {
        if (!NAME.matcher(member.name()).matches()) throw new IOException("Invalid Minecraft name");
        data.writeUTF(member.name());
        data.writeByte(member.role().ordinal());
    }

    private static Member readMember(DataInputStream data) throws IOException {
        String name = data.readUTF();
        int role = data.readUnsignedByte();
        if (role >= Role.values().length || !NAME.matcher(name).matches()) throw new IOException("Invalid staff member");
        return new Member(name, Role.values()[role]);
    }
}
