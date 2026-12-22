package cashier_manager.model;

public class Cashier {
    private int cashierId;
    private String name;
    private String email;
    private String phone;
    private boolean isMinor;
    private double maxWeeklyHours;
    private double hourlyWage;

    public Cashier(int cashierId, String name, String email, String phone,
                   boolean isMinor, double maxWeeklyHours, double hourlyWage) {
        this.cashierId = cashierId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.isMinor = isMinor;
        this.maxWeeklyHours = maxWeeklyHours;
        this.hourlyWage = hourlyWage;
    }

    public int getCashierId() { 
        return cashierId; 
    }
    public String getName() { 
        return name; 
    }
    public void setName(String name) { 
        this.name = name; 
    }
    public String getEmail() { 
        return email; 
    }
    public void setEmail(String email) { 
        this.email = email; 
    }
    public String getPhone() { 
        return phone; 
    }
    public void setPhone(String phone) { 
        this.phone = phone; 
    }
    public boolean isMinor() { 
        return isMinor; 
    }
    public void setMinor(boolean isMinor) { 
        this.isMinor = isMinor; 
    }
    public double getMaxWeeklyHours() { 
        return maxWeeklyHours; 
    }
    public void setMaxWeeklyHours(double h) { 
        this.maxWeeklyHours = h; 
    }
    public double getHourlyWage() { 
        return hourlyWage; 
    }
    public void setHourlyWage(double w) { 
        this.hourlyWage = w; 
    }

    @Override public boolean equals(Object o) {
        return o instanceof Cashier c && c.cashierId == cashierId;
    }
    @Override public int hashCode() { return Integer.hashCode(cashierId); }
    @Override public String toString() { return name; }
}