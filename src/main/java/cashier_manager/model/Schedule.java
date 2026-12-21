package cashier_manager.model;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import soccer.model.Cashier;
import soccer.model.ShiftSlot;

/** One week of shifts: 7 days x 6 slots, each holding a list of assigned cashiers. */
public class Schedule {
    public static final String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    private final Map<String, List<Cashier>> cells = new HashMap<>();

    private static String key(String day, ShiftSlot slot) { return day + "|" + slot.slotId; }

    public List<Cashier> get(String day, ShiftSlot slot) {
        return cells.computeIfAbsent(key(day, slot), k -> new ArrayList<>());
    }

    public void add(String day, ShiftSlot slot, Cashier c) {
        List<Cashier> list = get(day, slot);
        if (!list.contains(c)) list.add(c);
    }

    public void remove(String day, ShiftSlot slot, Cashier c) { get(day, slot).remove(c); }

    public void clear() { cells.clear(); }

    /** True if the cashier already works any shift on this day. */
    public boolean works(Cashier c, String day) {
        for (ShiftSlot s : ShiftSlot.ALL) if (get(day, s).contains(c)) return true;
        return false;
    }

    /** The slot this cashier works on this day, or null. */
    public ShiftSlot slotOn(Cashier c, String day) {
        for (ShiftSlot s : ShiftSlot.ALL) if (get(day, s).contains(c)) return s;
        return null;
    }

    public double paidHours(Cashier c) {
        double total = 0;
        for (String d : DAYS)
            for (ShiftSlot s : ShiftSlot.ALL)
                if (get(d, s).contains(c)) total += s.paidHours;
        return total;
    }
}