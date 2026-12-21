package cashier_manager.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The scheduling algorithm, alerts, and pay calculation from the IA. */
public class Scheduler {
    public static double MAX_SHIFT_HOURS = 9;      // changeable for testing (criterion 6d)
    public static final double LUNCH_HOURS = 0.5;
    public static final int MIN_CASHIERS = 2;
    public static final int MAX_CASHIERS = 4;
    public static final BigDecimal TAX_RATE = new BigDecimal("0.15");

    public static String availKey(String day, String slotLabel) { return day + "|" + slotLabel; }

    public static boolean isAvailable(Map<Integer, Set<String>> avail, Cashier c, String day, ShiftSlot slot) {
        Set<String> set = avail.get(c.getCashierId());
        return set != null && set.contains(availKey(day, slot.label));
    }

    /**
     * canAssign from the IA. Returns null if the cashier CAN work the shift,
     * otherwise a message saying which rule is broken.
     * enforceMax = true for the algorithm (stop at 4), false for manual Add
     * (manual overstaffing is allowed but shows up in the Alerts panel).
     */
    public static String canAssign(Cashier c, String day, ShiftSlot slot, Schedule sched,
                                   Map<Integer, Set<String>> avail, boolean enforceMax) {
        if (!isAvailable(avail, c, day, slot))
            return c.getName() + " is not available for " + day + " " + slot.label + ".";
        if (sched.works(c, day))
            return c.getName() + " is already working on " + day + " (double-booking).";
        if (slot.paidHours + LUNCH_HOURS > MAX_SHIFT_HOURS)
            return slot.label + " is longer than the maximum shift length of " + MAX_SHIFT_HOURS + " hours.";
        if (sched.paidHours(c) + slot.paidHours > c.getMaxWeeklyHours())
            return c.getName() + " would go over their weekly cap of " + c.getMaxWeeklyHours() + " hours.";
        if (enforceMax && sched.get(day, slot).size() >= MAX_CASHIERS)
            return day + " " + slot.label + " already has " + MAX_CASHIERS + " cashiers.";
        return null;
    }

    private static class Shift {
        String day; ShiftSlot slot; int available;
    }

    /** generateSchedule from the IA. Fills the schedule and returns the alerts. */
    public static List<String> generate(List<Cashier> cashiers, Map<Integer, Set<String>> avail, Schedule sched) {
        sched.clear();

        List<Shift> shifts = new ArrayList<>();
        for (String d : Schedule.DAYS) {
            for (ShiftSlot s : ShiftSlot.ALL) {
                Shift sh = new Shift();
                sh.day = d; sh.slot = s;
                for (Cashier c : cashiers) if (isAvailable(avail, c, d, s)) sh.available++;
                shifts.add(sh);
            }
        }
        // hardest-to-fill shifts first (stable sort keeps day order for ties)
        shifts.sort((a, b) -> Integer.compare(a.available, b.available));

        for (Shift sh : shifts) {
            List<Cashier> candidates = new ArrayList<>();
            for (Cashier c : cashiers)
                if (canAssign(c, sh.day, sh.slot, sched, avail, true) == null) candidates.add(c);
            // least-worked first
            candidates.sort((a, b) -> Double.compare(sched.paidHours(a), sched.paidHours(b)));

            int i = 0;
            while (sched.get(sh.day, sh.slot).size() < MIN_CASHIERS && i < candidates.size()) {
                sched.add(sh.day, sh.slot, candidates.get(i));
                i++;
            }
        }
        return alerts(sched);
    }

    /** Understaffed / overstaffed shifts (checks all 42 shifts, including empty ones). */
    public static List<String> alerts(Schedule sched) {
        List<String> out = new ArrayList<>();
        for (String d : Schedule.DAYS) {
            for (ShiftSlot s : ShiftSlot.ALL) {
                int n = sched.get(d, s).size();
                if (n < MIN_CASHIERS)
                    out.add(d + " " + s.label + ": understaffed (" + n + " of " + MIN_CASHIERS + ")");
                else if (n > MAX_CASHIERS)
                    out.add(d + " " + s.label + ": overstaffed (" + n + " of " + MAX_CASHIERS + ")");
            }
        }
        return out;
    }

    public static boolean cellHasAlert(Schedule sched, String day, ShiftSlot slot) {
        int n = sched.get(day, slot).size();
        return n < MIN_CASHIERS || n > MAX_CASHIERS;
    }

    /** gross = paid hours x wage */
    public static BigDecimal grossPay(Cashier c, double paidHours) {
        return BigDecimal.valueOf(paidHours).multiply(BigDecimal.valueOf(c.getHourlyWage()))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** calculateNetPay from the IA: gross x (1 - 15%), rounded to cents. */
    public static BigDecimal netPay(Cashier c, double paidHours) {
        return BigDecimal.valueOf(paidHours).multiply(BigDecimal.valueOf(c.getHourlyWage()))
                .multiply(BigDecimal.ONE.subtract(TAX_RATE)).setScale(2, RoundingMode.HALF_UP);
    }
}