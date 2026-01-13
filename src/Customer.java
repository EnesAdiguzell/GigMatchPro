/**
 * Represents a customer on the platform.
 * Inherits basic properties from the User class.
 */
public class Customer extends User {

    // Financial statistics
    public int totalSpent;
    public int customerCancellations;
    
    // Employment statistics and status
    public int totalEmploymentCount;
    public String loyaltyTier; 

    // Data structures to track specific user relationships
    public HashTable<String, Boolean> personalBlacklist;
    public HashTable<String, Boolean> currentEmployments;

    public Customer(String id) {
        super(id); // Initialize the parent User class

        // Set default initial values
        this.totalSpent = 0;
        this.customerCancellations = 0;
        this.totalEmploymentCount = 0;
        this.loyaltyTier = "BRONZE";
        
        // Initialize HashTables to prevent errors (NullPointerException)
        this.personalBlacklist = new HashTable<>();
        this.currentEmployments = new HashTable<>();
    }
}