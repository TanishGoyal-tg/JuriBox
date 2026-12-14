package juribox.model;

import java.util.*;

/**
 * Represents a physical courtroom within the court complex.
 * Encapsulates room security features, daily operational availability, and booked schedules.
 */
public class Courtroom {
    private String courtroomId;
    private String roomName;
    private boolean highSecurity;
    // Map: Date (YYYY-MM-DD) -> Set of available time slots
    private Map<String, Set<Integer>> availableSlots;
    // Map: Date -> Set of booked time slots
    private Map<String, Set<Integer>> bookedSlots;
    // Set of schedule IDs currently assigned to this courtroom (insertion-ordered, O(1) add/remove)
    private Set<String> assignedScheduleIds;

    public Courtroom(String courtroomId, String roomName, boolean highSecurity) {
        if (courtroomId == null || courtroomId.trim().isEmpty()) {
            throw new IllegalArgumentException("Courtroom ID cannot be null or empty.");
        }
        if (roomName == null || roomName.trim().isEmpty()) {
            throw new IllegalArgumentException("Room name cannot be null or empty.");
        }
        this.courtroomId = courtroomId.trim().toUpperCase();
        this.roomName = roomName.trim();
        this.highSecurity = highSecurity;
        this.availableSlots = new HashMap<>();
        this.bookedSlots = new HashMap<>();
        this.assignedScheduleIds = new LinkedHashSet<>();
    }

    public String getCourtroomId() {
        return courtroomId;
    }

    public String getRoomName() {
        return roomName;
    }

    public void setRoomName(String roomName) {
        if (roomName != null && !roomName.trim().isEmpty()) {
            this.roomName = roomName.trim();
        }
    }

    public boolean isHighSecurity() {
        return highSecurity;
    }

    public void setHighSecurity(boolean highSecurity) {
        this.highSecurity = highSecurity;
    }

    public List<String> getAssignedScheduleIds() {
        return Collections.unmodifiableList(new ArrayList<>(assignedScheduleIds));
    }

    public void setAvailability(String date, Set<Integer> slots) {
        if (date == null || date.trim().isEmpty()) {
            throw new IllegalArgumentException("Date cannot be null or empty.");
        }
        Objects.requireNonNull(slots, "Slots cannot be null.");
        String normalizedDate = date.trim();
        availableSlots.put(normalizedDate, new TreeSet<>(slots));
        bookedSlots.putIfAbsent(normalizedDate, new TreeSet<>());
    }

    public void setDefaultAvailability(String date, int maxSlots) {
        Set<Integer> slots = new TreeSet<>();
        for (int i = 1; i <= maxSlots; i++) {
            slots.add(i);
        }
        setAvailability(date, slots);
    }

    public Set<Integer> getAvailableSlotsForDate(String date) {
        if (date == null) return Collections.emptySet();
        Set<Integer> slots = availableSlots.get(date.trim());
        return slots != null ? Collections.unmodifiableSet(slots) : Collections.emptySet();
    }

    public Set<Integer> getBookedSlotsForDate(String date) {
        if (date == null) return Collections.emptySet();
        Set<Integer> slots = bookedSlots.get(date.trim());
        return slots != null ? Collections.unmodifiableSet(slots) : Collections.emptySet();
    }

    public boolean isAvailable(String date, int startSlot, int duration) {
        if (date == null || startSlot < 1 || duration <= 0) {
            return false;
        }
        String normalizedDate = date.trim();
        Set<Integer> workingSlots = availableSlots.get(normalizedDate);
        if (workingSlots == null) {
            return false;
        }
        Set<Integer> booked = bookedSlots.getOrDefault(normalizedDate, Collections.emptySet());

        for (int s = startSlot; s < startSlot + duration; s++) {
            if (!workingSlots.contains(s) || booked.contains(s)) {
                return false;
            }
        }
        return true;
    }

    public void bookSlots(String date, int startSlot, int duration, String scheduleId) {
        if (date == null || date.trim().isEmpty() || startSlot < 1 || duration <= 0) {
            throw new IllegalArgumentException("Invalid booking slot parameters.");
        }
        String normalizedDate = date.trim();
        bookedSlots.putIfAbsent(normalizedDate, new TreeSet<>());
        Set<Integer> booked = bookedSlots.get(normalizedDate);
        for (int s = startSlot; s < startSlot + duration; s++) {
            booked.add(s);
        }
        if (scheduleId != null && !scheduleId.trim().isEmpty()) {
            assignedScheduleIds.add(scheduleId.trim().toUpperCase());
        }
    }

    public void releaseSlots(String date, int startSlot, int duration, String scheduleId) {
        if (date == null || startSlot < 1 || duration <= 0) {
            return;
        }
        Set<Integer> booked = bookedSlots.get(date.trim());
        if (booked != null) {
            for (int s = startSlot; s < startSlot + duration; s++) {
                booked.remove(s);
            }
        }
        if (scheduleId != null) {
            assignedScheduleIds.remove(scheduleId.trim().toUpperCase());
        }
    }

    public int getTotalBookedSlotsCount() {
        int count = 0;
        for (Set<Integer> slots : bookedSlots.values()) {
            count += slots.size();
        }
        return count;
    }

    public int getTotalAvailableSlotsCount() {
        int count = 0;
        for (Set<Integer> slots : availableSlots.values()) {
            count += slots.size();
        }
        return count;
    }

    public Map<String, Set<Integer>> getAllAvailableSlots() {
        return unmodifiableSlotMap(availableSlots);
    }

    public Map<String, Set<Integer>> getAllBookedSlots() {
        return unmodifiableSlotMap(bookedSlots);
    }

    private static Map<String, Set<Integer>> unmodifiableSlotMap(Map<String, Set<Integer>> source) {
        Map<String, Set<Integer>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Set<Integer>> entry : source.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableSet(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Courtroom courtroom = (Courtroom) o;
        return Objects.equals(courtroomId, courtroom.courtroomId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(courtroomId);
    }

    @Override
    public String toString() {
        return String.format("[%s] %-20s | High Security: %-3s | Active Cases: %d",
                courtroomId, roomName, (highSecurity ? "Yes" : "No"), assignedScheduleIds.size());
    }
}

