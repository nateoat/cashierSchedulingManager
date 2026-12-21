package cashier_manager.model;

import java.time.LocalTime;
import java.util.List;

/** The six fixed shift types from the IA. Paid hours = length minus 0.5 hour lunch. */
public class ShiftSlot {
    public final int slotId;
    public final String label;
    public final LocalTime start;
    public final LocalTime end;
    public final double paidHours;

    public ShiftSlot(int slotId, String label, int startHour, int endHour) {
        this.slotId = slotId;
        this.label = label;
        this.start = LocalTime.of(startHour, 0);
        this.end = LocalTime.of(endHour, 0);
        this.paidHours = (endHour - startHour) - 0.5;
    }

    public static final List<ShiftSlot> ALL = List.of(
        new ShiftSlot(1, "7am-3pm", 7, 15),
        new ShiftSlot(2, "9am-3pm", 9, 15),
        new ShiftSlot(3, "10am-7pm", 10, 19),
        new ShiftSlot(4, "11am-8pm", 11, 20),
        new ShiftSlot(5, "3pm-9pm", 15, 21),
        new ShiftSlot(6, "3pm-10pm", 15, 22));

    public static ShiftSlot byId(int id) {
        for (ShiftSlot s : ALL) if (s.slotId == id) return s;
        return null;
    }

    /** Case/space-insensitive lookup, e.g. " 3PM-9pm " finds "3pm-9pm". Null if not valid. */
    public static ShiftSlot byLabel(String label) {
        if (label == null) return null;
        String x = label.replace(" ", "").toLowerCase();
        for (ShiftSlot s : ALL) if (s.label.equals(x)) return s;
        return null;
    }

    @Override public String toString() { return label; }
}