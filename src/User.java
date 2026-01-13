/**
 * Abstract base class for all users (Freelancers and Customers).
 */
public abstract class User {
    
    // Unique identifier for the user
    protected String id;

    // Constructor
    public User(String id) {
        this.id = id;
    }

    // Getter for the user ID
    public String getID() {
        return this.id;
    }
}