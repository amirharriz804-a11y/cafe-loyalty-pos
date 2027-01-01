package model;

public class Customer {
    private int customerId;
    private String name;
    private String phone;
    private int points;
    private String membershipTier = "BRONZE";
    private boolean active = true;

    public int getCustomerId() { return customerId; }
    public void setCustomerId(int customerId) { this.customerId = customerId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public String getMembershipTier() { return membershipTier; }
    public void setMembershipTier(String membershipTier) { this.membershipTier = membershipTier; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}