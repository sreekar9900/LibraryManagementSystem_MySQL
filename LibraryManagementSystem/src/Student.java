/**
 * Represents a student registered with the library.
 * The student ID is fixed once created; all other details can be updated.
 */
public class Student {

    private final String id;
    private String name;
    private String registrationNumber;
    private String contact;

    public Student(String id, String name, String registrationNumber, String contact) {
        this.id = id;
        this.name = name;
        this.registrationNumber = registrationNumber;
        this.contact = contact;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    @Override
    public String toString() {
        return id + " | " + name + " | " + registrationNumber + " | " + contact;
    }
}
