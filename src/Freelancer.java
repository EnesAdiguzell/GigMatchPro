/**
 * Represents a freelancer on the platform.
 * Inherits basic properties from the User class.
 */
public class Freelancer extends User {

    // Profile details
    public String serviceType;
    public int price;

    // Skill ratings
    public int skillTechnical;
    public int skillCommunication;
    public int skillCreativity;
    public int skillEfficiency;
    public int skillAttention;

    // Performance metrics
    public double averageRating;
    public int completedJobs;
    public int cancelledJobs;
    
    // Current status flags
    public boolean isAvailable;
    public boolean isBurnedOut;
    public boolean isPlatformBlacklisted;

    // Monthly simulation tracking
    public int jobsThisMonth;
    public int cancelsThisMonth;
    
    // Pending updates (waiting for the month to end)
    public String pendingServiceType;
    public int pendingPrice;

    // Calculated score for ranking
    public long compositeScore;

    public Freelancer(String id, String serviceType, int price, 
                      int t, int c, int r, int e, int a) {
        super(id); // Initialize parent User class
        
        this.serviceType = serviceType;
        this.price = price;

        // Initialize skills
        this.skillTechnical = t;
        this.skillCommunication = c;
        this.skillCreativity = r;
        this.skillEfficiency = e;
        this.skillAttention = a;

        // Set default performance values
        this.averageRating = 5.0; // Starts with a perfect score
        this.completedJobs = 0; 
        this.cancelledJobs = 0;
        
        // Set initial status
        this.isAvailable = true;
        this.isBurnedOut = false;
        this.isPlatformBlacklisted = false;
        
        // Reset monthly counters
        this.jobsThisMonth = 0;
        this.cancelsThisMonth = 0;
        
        // Initialize pending changes
        this.pendingServiceType = null;
        this.pendingPrice = 0;
    }

    public long getCompositeScore() {
        return this.compositeScore;
    }
}