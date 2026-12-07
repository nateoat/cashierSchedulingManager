package soccer.model;

public class Cashier {
    private int cashierId;
    private String name;
    private boolean isMinor;
    private double maxWeeklyHours;

    public Cashier(int cashierId, String name, boolean isMinor, double maxWeeklyHours) {
        this.cashierId = cashierId;
        this.name = name;
        this.isMinor = isMinor;
        this.maxWeeklyHours = maxWeeklyHours;
    }

    public int getCashierId() { return cashierId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isMinor() { return isMinor; }
    public void setMinor(boolean isMinor) { this.isMinor = isMinor; }
    public double getMaxWeeklyHours() { return maxWeeklyHours; }
    public void setMaxWeeklyHours(double maxWeeklyHours) { this.maxWeeklyHours = maxWeeklyHours; }
}