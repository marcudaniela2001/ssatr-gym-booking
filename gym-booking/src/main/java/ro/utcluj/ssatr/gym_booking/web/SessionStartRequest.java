package ro.utcluj.ssatr.gym_booking.web;

public class SessionStartRequest {
    private String equipment;
    private String name;

    public String getEquipment() { return equipment; }
    public void setEquipment(String equipment) { this.equipment = equipment; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
