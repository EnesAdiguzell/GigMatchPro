import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;

/**
 * GigMatchPro (The Main Controller)
 * * This class acts as the central nervous system of the platform. It orchestrates:
 * 1. User Management (Registration, Storage).
 * 2. Job Lifecycle (Request, Employment, Completion, Cancellation).
 * 3. Algorithmic Ranking (Updating scores, managing MaxHeaps).
 * 4. Time Simulation (Monthly updates, burnout logic).
 */
public class GigMatchPro {

    // --- Core Data Structures ---

    // Fast lookups for Users by ID (O(1) average time complexity).
    private HashTable<String, User> userDatabase;
    
    // Lists to iterate through all users (used primarily during 'simulateMonth').
    private ArrayList<Freelancer> allFreelancers;
    private ArrayList<Customer> allCustomers;
    
    // Tracks current job engagements. 
    // Key: Freelancer ID, Value: Customer ID. 
    // Ensures a freelancer cannot have multiple active jobs simultaneously.
    private HashTable<String, String> activeJobs; 
    
    // Stores skill weights for each service type (e.g., "paint" -> [70, 60, ...]).
    private HashTable<String, int[]> serviceProfiles; 
    
    // The Ranking System: An array of MaxHeaps. 
    // Each index corresponds to a specific service type. 
    // This allows us to find the top-rated freelancer for any service in O(1) time.
    private MaxHeap[] rankingHeapsArray; 
    
    // Helper map to quickly find which index in 'rankingHeapsArray' belongs to a service name.
    private HashTable<String, Integer> serviceNameToArrayIndex;

    public GigMatchPro() {
        this.userDatabase = new HashTable<>();
        this.allFreelancers = new ArrayList<>();
        this.allCustomers = new ArrayList<>();
        this.activeJobs = new HashTable<>();
        
        initializeServices();
    }

    /**
     * Loads the 10 predefined service types. 
     * Each service gets its own MaxHeap to maintain a sorted ranking of freelancers.
     */
    private void initializeServices() {
        this.serviceProfiles = new HashTable<>();
        this.rankingHeapsArray = new MaxHeap[10];
        this.serviceNameToArrayIndex = new HashTable<>();

        // Weights represent the importance of: Technical, Communication, Creativity, Efficiency, Attention.
        addService(0, "paint", new int[]{70, 60, 50, 85, 90});
        addService(1, "web_dev", new int[]{95, 75, 85, 80, 90});
        addService(2, "graphic_design", new int[]{75, 85, 95, 70, 85});
        addService(3, "data_entry", new int[]{50, 50, 30, 95, 95});
        addService(4, "tutoring", new int[]{80, 95, 70, 90, 75});
        addService(5, "cleaning", new int[]{40, 60, 40, 90, 85});
        addService(6, "writing", new int[]{70, 85, 90, 80, 95});
        addService(7, "photography", new int[]{85, 80, 90, 75, 90});
        addService(8, "plumbing", new int[]{85, 65, 60, 90, 85});
        addService(9, "electrical", new int[]{90, 65, 70, 95, 95});
    }

    private void addService(int index, String name, int[] skills) {
        serviceProfiles.put(name, skills);
        rankingHeapsArray[index] = new MaxHeap();
        serviceNameToArrayIndex.put(name, index);
    }

    // --- Command Processor ---

    /**
     * Parses the raw input line and dispatches it to the specific handler method.
     * Includes a global try-catch block to prevent the system from crashing on bad input.
     */
    public void processCommand(String command, BufferedWriter writer) throws IOException {
        String[] parts = command.split("\\s+");
        String operation = parts[0];

        try {
            switch (operation) {
                case "register_customer":
                    registerCustomer(parts, writer);
                    break;
                case "register_freelancer":
                    registerFreelancer(parts, writer);
                    break;
                case "request_job":
                    requestJob(parts, writer);
                    break;
                case "employ_freelancer":
                case "employ":
                    employFreelancer(parts, writer);
                    break;
                case "complete_and_rate":
                    completeAndRate(parts, writer);
                    break;
                case "cancel_by_freelancer":
                    cancelByFreelancer(parts, writer);
                    break;
                case "cancel_by_customer":
                    cancelByCustomer(parts, writer);
                    break;
                case "blacklist":
                    blacklist(parts, writer);
                    break;
                case "unblacklist":
                    unblacklist(parts, writer);
                    break;
                case "change_service":
                    changeService(parts, writer);
                    break;
                case "simulate_month":
                    simulateMonth(parts, writer);
                    break;
                case "query_freelancer":
                    queryFreelancer(parts, writer);
                    break;
                case "query_customer":
                    queryCustomer(parts, writer);
                    break;
                case "update_skill":
                    updateSkill(parts, writer);
                    break;
            }
        } catch (Exception e) {
            // Logic errors (e.g., "User not found") are caught here and written to the output file.
            writer.write("Some error occurred in " + operation + ".");
            writer.newLine();
        }
    }

    // --- The Scoring Algorithm ---

    /**
     * Calculates the 'Composite Score' which determines a freelancer's rank.
     * Formula components:
     * 1. Skill Score (55%): Weighted average based on service requirements.
     * 2. Rating Score (25%): Based on customer feedback (1-5 stars).
     * 3. Reliability Score (20%): Ratio of completed jobs vs total jobs.
     * 4. Burnout Penalty: Strict deduction if the freelancer is overworked.
     */
    private long calculateScore(Freelancer f, String serviceType) {
        int[] s = serviceProfiles.get(serviceType);
        if (s == null) return 0;

        // 1. Calculate Weighted Skill Score (Dot Product)
        // We multiply each freelancer skill by the corresponding service weight.
        long dotProduct = (long)f.skillTechnical * s[0] +
                          (long)f.skillCommunication * s[1] +
                          (long)f.skillCreativity * s[2] +
                          (long)f.skillEfficiency * s[3] +
                          (long)f.skillAttention * s[4];
        
        long sumOfWeights = s[0] + s[1] + s[2] + s[3] + s[4];
        if (sumOfWeights == 0) sumOfWeights = 1; // Prevent division by zero
        
        // Normalize to a 0-1 range
        double skillScore = (double)dotProduct / (100.0 * sumOfWeights);

        // 2. Normalize Rating (0-1 range)
        double ratingScore = f.averageRating / 5.0;

        // 3. Calculate Reliability
        double reliabilityScore;
        int totalHistory = f.completedJobs + f.cancelledJobs;
        
        if (totalHistory == 0) {
            reliabilityScore = 1.0; // New freelancers start with perfect reliability logic
        } else {
            reliabilityScore = (double)f.completedJobs / totalHistory; 
        }

        // 4. Determine Burnout Penalty
        double burnoutPenalty = f.isBurnedOut ? 0.45 : 0.0;
        
        // Combine all factors into a large integer for the Heap comparison.
        // Using 10000.0 allows us to keep precision when converting to long.
        double rawComposite = 10000.0 * (
                0.55 * skillScore +
                0.25 * ratingScore +
                0.20 * reliabilityScore -
                burnoutPenalty
        );
        
        return (long) Math.floor(rawComposite);
    }

    // --- Implementation of Operations ---

    private void registerCustomer(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        if (userDatabase.get(custID) != null) {
            throw new RuntimeException("ID already exists.");
        }
        
        Customer c = new Customer(custID);
        userDatabase.put(custID, c);
        allCustomers.add(c);
        
        writer.write("registered customer " + custID);
        writer.newLine();
    }

    private void registerFreelancer(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        String serviceType = parts[2];
        
        // Validation
        if (userDatabase.get(fID) != null) { throw new RuntimeException("ID already exists."); }
        if (serviceProfiles.get(serviceType) == null) { throw new RuntimeException("Service not found."); }

        int price = Integer.parseInt(parts[3]);
        int t = Integer.parseInt(parts[4]); // Technical
        int c = Integer.parseInt(parts[5]); // Communication
        int r = Integer.parseInt(parts[6]); // CReativity
        int e = Integer.parseInt(parts[7]); // Efficiency
        int a = Integer.parseInt(parts[8]); // Attention

        Freelancer f = new Freelancer(fID, serviceType, price, t, c, r, e, a);
        
        // Initial Score Calculation is required before inserting into the Heap
        f.compositeScore = calculateScore(f, serviceType);

        userDatabase.put(fID, f);
        allFreelancers.add(f);
        
        // Insert into the specific service's MaxHeap
        int heapIndex = serviceNameToArrayIndex.get(serviceType);
        rankingHeapsArray[heapIndex].insert(f);

        writer.write("registered freelancer " + fID);
        writer.newLine();
    }

    /**
     * Finds the best freelancers for a job request.
     * Uses TopKSelector to virtually traverse the Heap without destroying it.
     */
    private void requestJob(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        String serviceType = parts[2];
        int k = Integer.parseInt(parts[3]); // Number of candidates to list

        Customer c = (Customer) userDatabase.get(custID);
        int[] sProfile = serviceProfiles.get(serviceType);

        if (c == null || sProfile == null) {
            writer.write("Some error occurred in request_job.");
            writer.newLine();
            return;
        }

        // Retrieve the correct heap for this service
        int heapIndex = serviceNameToArrayIndex.get(serviceType);
        MaxHeap heap = rankingHeapsArray[heapIndex];

        // Use the TopKSelector helper class.
        // This is crucial because we need to skip unavailable/blacklisted freelancers
        // without removing them from the main heap structure.
        TopKSelector selector = new TopKSelector(heap);
        ArrayList<Freelancer> topCandidates = selector.getTopKAvailable(k, c);

        if (topCandidates.isEmpty()) {
            writer.write("no freelancers available");
            writer.newLine();
            return;
        }

        // Output the list of candidates for verification/logging
        writer.write("available freelancers for " + serviceType + " (top " + topCandidates.size() + "):");
        writer.newLine();

        for (Freelancer f : topCandidates) {
            writer.write(f.getID() + " - ");
            writer.write(String.format(Locale.US, 
                "composite: %d, price: %d, rating: %.1f", 
                f.getCompositeScore(), f.price, f.averageRating));
            writer.newLine();
        }

        // Auto-Employ Logic: The best candidate (index 0) is automatically hired.
        Freelancer bestFreelancer = topCandidates.get(0);

        // Update state to "Busy"
        bestFreelancer.isAvailable = false;
        activeJobs.put(bestFreelancer.getID(), c.getID());
        c.currentEmployments.put(bestFreelancer.getID(), true);
        c.totalEmploymentCount++;

        writer.write("auto-employed best freelancer: " + bestFreelancer.getID() + " for customer " + c.getID());
        writer.newLine();
    }
    
    private void completeAndRate(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        int rating = Integer.parseInt(parts[2]);

        // Verify active job exists
        String custID = activeJobs.remove(fID); // Removes mapping and returns Customer ID
        if (custID == null) { throw new RuntimeException("Freelancer has no active job."); }

        Freelancer f = (Freelancer) userDatabase.get(fID);
        Customer c = (Customer) userDatabase.get(custID);
        if (f == null || c == null) { throw new RuntimeException("User not found."); }
        
        // Free the freelancer and customer
        c.currentEmployments.remove(fID);
        f.isAvailable = true; 

        // --- Mathematical Update of Average Rating ---
        // We update the average cumulatively to avoid storing every single rating history.
        // Formula: new_avg = (old_avg * old_count + new_rating) / (new_count)
        // Note: We use (n+1) for old_count logic as per specific project arithmetic rules.
        int n = f.completedJobs + f.cancelledJobs;
        f.averageRating = ((f.averageRating * (n + 1)) + rating) / (n + 2.0);
        
        f.completedJobs++; 
        f.jobsThisMonth++;
        
        // Financial Processing
        c.totalSpent += getCustomerPayment(c, f.price);
        
        // RPG Element: Skill Improvement
        // If the job was done well (4+ stars), the freelancer's relevant skills improve.
        if (rating >= 4) {
            applySkillGains(f);
        }

        // IMPORTANT: Score changed, so Heap position is likely invalid.
        // We calculate the new score and bubble it up/down in the heap.
        f.compositeScore = calculateScore(f, f.serviceType);
        rankingHeapsArray[serviceNameToArrayIndex.get(f.serviceType)].updateFreelancer(fID);
        
        writer.write(String.format("%s completed job for %s with rating %d", fID, custID, rating));
        writer.newLine();
    }
    
    /**
     * Simulates the passage of time (end of month).
     * 1. Updates Burnout status based on monthly workload.
     * 2. Processes queued Service Changes (Freelancers changing careers).
     * 3. Updates Customer Loyalty Tiers.
     * 4. Resets monthly counters.
     */
    private void simulateMonth(String[] parts, BufferedWriter writer) throws IOException {
        
        // Queue to hold freelancers who want to change service.
        // We cannot change service inside the main loop because it modifies the Heaps we are iterating over.
        ArrayList<Freelancer> serviceChangeQueue = new ArrayList<>();
        
        // Pass 1: Update Status and Scores
        for (int i = 0; i < allFreelancers.size(); i++) {
            Freelancer f = allFreelancers.get(i);
            
            // Burnout Logic: >5 jobs = Burnout, <=2 jobs = Recovery
            if (!f.isBurnedOut && f.jobsThisMonth >= 5) {
                f.isBurnedOut = true;
            } else if (f.isBurnedOut && f.jobsThisMonth <= 2) {
                f.isBurnedOut = false;
            }
            
            // Recalculate score (Burnout status affects score significantly)
            f.compositeScore = calculateScore(f, f.serviceType);
            
            // Reset counters for next month
            f.jobsThisMonth = 0;
            f.cancelsThisMonth = 0;

            // Check if a service change was requested
            if (f.pendingServiceType != null) {
                serviceChangeQueue.add(f);
            }
        }
        
        // Update Customer Loyalty based on total spending
        for (int i = 0; i < allCustomers.size(); i++) {
            Customer c = allCustomers.get(i);
            c.loyaltyTier = getLoyaltyTier(c); 
        }

        // Pass 2: Process Service Changes safely
        for (int i = 0; i < serviceChangeQueue.size(); i++) {
            Freelancer f = serviceChangeQueue.get(i);
            
            // Remove from Old Service Heap
            int oldHeapIndex = serviceNameToArrayIndex.get(f.serviceType);
            rankingHeapsArray[oldHeapIndex].remove(f.getID());
            
            // Apply changes
            f.serviceType = f.pendingServiceType;
            f.price = f.pendingPrice;
            f.pendingServiceType = null;
            f.pendingPrice = 0;
            
            // Calculate score for the NEW service weights
            f.compositeScore = calculateScore(f, f.serviceType);
            
            // Insert into New Service Heap
            int newHeapIndex = serviceNameToArrayIndex.get(f.serviceType);
            rankingHeapsArray[newHeapIndex].insert(f);
        }
        
        // Final Step: Rebuild Heaps
        // Since many scores changed (due to burnout toggling), the heap order might be violated.
        // Rebuilding ensures the tree property (Parent > Child) is restored.
        for (int i = 0; i < rankingHeapsArray.length; i++) {
            rankingHeapsArray[i].rebuildHeap();
        }

        writer.write("month complete");
        writer.newLine();
    }
    
    private void employFreelancer(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        String fID = parts[2];

        Customer c = (Customer) userDatabase.get(custID);
        Freelancer f = (Freelancer) userDatabase.get(fID);
        
        // Strict Validation Chain
        if (c == null || f == null) { throw new RuntimeException("User not found."); }
        if (f.isPlatformBlacklisted) { throw new RuntimeException("Freelancer is banned."); }
        if (activeJobs.get(fID) != null) { throw new RuntimeException("Freelancer is unavailable."); }
        if (c.personalBlacklist.get(fID) != null) { throw new RuntimeException("Freelancer is blacklisted."); }

        // Lock the freelancer
        f.isAvailable = false;
        activeJobs.put(fID, custID);
        c.currentEmployments.put(fID, true);
        c.totalEmploymentCount++;
        
        writer.write(String.format("%s employed %s for %s", custID, fID, f.serviceType));
        writer.newLine();
    }

    private void cancelByFreelancer(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        
        String custID = activeJobs.remove(fID);
        if (custID == null) { throw new RuntimeException("Freelancer has no active job."); }

        Freelancer f = (Freelancer) userDatabase.get(fID);
        Customer c = (Customer) userDatabase.get(custID);
        if (f == null || c == null) { throw new RuntimeException("User not found."); }
        
        c.currentEmployments.remove(fID);
        f.isAvailable = true;
        
        // --- Penalty Calculation ---
        // Cancellation is treated as a severe rating penalty.
        // It effectively simulates adding a "0" rating to the average.
        int n = f.completedJobs + f.cancelledJobs;
        f.averageRating = (f.averageRating * (n + 1)) / (n + 2.0); 
        
        f.cancelledJobs++; 
        f.cancelsThisMonth++;
        
        // Stat Decay: Freelancer loses skills due to unprofessionalism
        f.skillTechnical = Math.max(0, f.skillTechnical - 3);
        f.skillCommunication = Math.max(0, f.skillCommunication - 3);
        f.skillCreativity = Math.max(0, f.skillCreativity - 3);
        f.skillEfficiency = Math.max(0, f.skillEfficiency - 3);
        f.skillAttention = Math.max(0, f.skillAttention - 3);
        
        // Update Score and Heap
        f.compositeScore = calculateScore(f, f.serviceType);
        rankingHeapsArray[serviceNameToArrayIndex.get(f.serviceType)].updateFreelancer(fID);

        writer.write(String.format("cancelled by freelancer: %s cancelled %s", fID, custID));
        writer.newLine();

        // Platform Ban Logic: Too many cancellations in one month = Permaban
        if (!f.isPlatformBlacklisted && f.cancelsThisMonth >= 5) {
            f.isPlatformBlacklisted = true;
            writer.write("platform banned freelancer: " + fID);
            writer.newLine();
        }
    }

    private void cancelByCustomer(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        String fID = parts[2];
        
        String activeCustID = activeJobs.remove(fID);
        
        // Security check: Ensure the person canceling is actually the employer
        if (activeCustID == null || !activeCustID.equals(custID)) {
            throw new RuntimeException("Employment not found or mismatch.");
        }
        
        Freelancer f = (Freelancer) userDatabase.get(fID);
        Customer c = (Customer) userDatabase.get(custID);
        if (f == null || c == null) { throw new RuntimeException("User not found."); }

        c.currentEmployments.remove(fID);
        f.isAvailable = true;
        c.customerCancellations++; // Recorded for loyalty tier penalty

        writer.write(String.format("cancelled by customer: %s cancelled %s", custID, fID));
        writer.newLine();
    }
    
    private void changeService(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        String newService = parts[2];
        int newPrice = Integer.parseInt(parts[3]);

        Freelancer f = (Freelancer) userDatabase.get(fID);
        if (f == null) { throw new RuntimeException("Freelancer not found."); }
        if (serviceProfiles.get(newService) == null) { throw new RuntimeException("Service not found."); }

        // We do not execute this immediately. It is queued for the end of the month.
        // See: simulateMonth()
        String oldService = f.serviceType;
        f.pendingServiceType = newService;
        f.pendingPrice = newPrice;
        
        writer.write(String.format("service change for %s queued from %s to %s", fID, oldService, newService));
        writer.newLine();
    }
    
    private void updateSkill(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        Freelancer f = (Freelancer) userDatabase.get(fID);
        if (f == null) { throw new RuntimeException("Freelancer not found."); }
        
        f.skillTechnical = Integer.parseInt(parts[2]);
        f.skillCommunication = Integer.parseInt(parts[3]);
        f.skillCreativity = Integer.parseInt(parts[4]);
        f.skillEfficiency = Integer.parseInt(parts[5]);
        f.skillAttention = Integer.parseInt(parts[6]);
        
        f.compositeScore = calculateScore(f, f.serviceType);
        rankingHeapsArray[serviceNameToArrayIndex.get(f.serviceType)].updateFreelancer(fID);

        writer.write(String.format("updated skills of %s for %s", fID, f.serviceType));
        writer.newLine();
    }

    private void blacklist(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        String fID = parts[2];
        Customer c = (Customer) userDatabase.get(custID);
        
        if (c == null || userDatabase.get(fID) == null) { throw new RuntimeException("User not found."); }
        if (c.personalBlacklist.get(fID) != null) { throw new RuntimeException("Already blacklisted."); }
        
        c.personalBlacklist.put(fID, true);
        writer.write(String.format("%s blacklisted %s", custID, fID));
        writer.newLine();
    }

    private void unblacklist(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        String fID = parts[2];
        Customer c = (Customer) userDatabase.get(custID);
        
        if (c == null || userDatabase.get(fID) == null) { throw new RuntimeException("User not found."); }
        if (c.personalBlacklist.get(fID) == null) { throw new RuntimeException("Not blacklisted."); }
        
        c.personalBlacklist.remove(fID);
        writer.write(String.format("%s unblacklisted %s", custID, fID));
        writer.newLine();
    }
    
    private void queryFreelancer(String[] parts, BufferedWriter writer) throws IOException {
        String fID = parts[1];
        Freelancer f = (Freelancer) userDatabase.get(fID);
        if (f == null) { throw new RuntimeException("Freelancer not found."); }
        
        // Formatted output of all freelancer stats
        String output = String.format(Locale.US,
            "%s: %s, price: %d, rating: %.1f, completed: %d, " +
            "cancelled: %d, skills: (%d,%d,%d,%d,%d), " +
            "available: %s, burnout: %s",
            f.getID(), f.serviceType, f.price, f.averageRating, 
            f.completedJobs, f.cancelledJobs,
            f.skillTechnical, f.skillCommunication, f.skillCreativity, 
            f.skillEfficiency, f.skillAttention,
            f.isAvailable ? "yes" : "no",
            f.isBurnedOut ? "yes" : "no"
        );
        writer.write(output);
        writer.newLine();
    }

    private void queryCustomer(String[] parts, BufferedWriter writer) throws IOException {
        String custID = parts[1];
        Customer c = (Customer) userDatabase.get(custID);
        if (c == null) { throw new RuntimeException("Customer not found."); }

        String tier = c.loyaltyTier; 
        
        String output = String.format(Locale.US,
            "%s: total spent: $%d, loyalty tier: %S, " + 
            "blacklisted freelancer count: %d, total employment count: %d",
            c.getID(), c.totalSpent, tier, 
            c.personalBlacklist.getSize(), c.totalEmploymentCount
        );
        writer.write(output);
        writer.newLine();
    }
    
    // --- Helper Methods ---

    /**
     * Improves the skills of a freelancer after a successful job.
     * Logic: Identify the 3 most important skills for the service and increase them.
     */
    private void applySkillGains(Freelancer f) {
        int[] s = serviceProfiles.get(f.serviceType);
        int[] indices = {0, 1, 2, 3, 4}; 

        // Simple Bubble Sort to find the indices of the highest weights.
        // We need to know WHICH skills are most important (indices), not just the values.
        for (int i = 0; i < 4; i++) {
            for (int j = i + 1; j < 5; j++) {
                int index_i = indices[i];
                int index_j = indices[j];
                
                boolean swap = false;
                // Compare weights
                if (s[index_j] > s[index_i]) {
                    swap = true;
                } else if (s[index_j] == s[index_i]) {
                    // Tie-breaking: Lower index has priority
                    if (index_j < index_i) {
                        swap = true;
                    }
                }
                
                if (swap) {
                    int temp = indices[i];
                    indices[i] = indices[j];
                    indices[j] = temp;
                }
            }
        }
        
        // Increase the top 3 skills
        updateSkillByIndex(f, indices[0], 2); // Top skill gets +2
        updateSkillByIndex(f, indices[1], 1); // 2nd skill gets +1
        updateSkillByIndex(f, indices[2], 1); // 3rd skill gets +1
    }
    
    private void updateSkillByIndex(Freelancer f, int index, int gain) {
        // Map index back to the specific skill field and clamp at 100
        if (index == 0) f.skillTechnical = Math.min(100, f.skillTechnical + gain);
        else if (index == 1) f.skillCommunication = Math.min(100, f.skillCommunication + gain);
        else if (index == 2) f.skillCreativity = Math.min(100, f.skillCreativity + gain);
        else if (index == 3) f.skillEfficiency = Math.min(100, f.skillEfficiency + gain);
        else if (index == 4) f.skillAttention = Math.min(100, f.skillAttention + gain);
    }

    /**
     * Calculates the payment amount after applying loyalty discounts.
     * Bronze: 0%, Silver: 5%, Gold: 10%, Platinum: 15%.
     */
    private int getCustomerPayment(Customer c, int price) {
        String tier = c.loyaltyTier;
        double subsidy = 0.0;
        
        if (tier.equals("SILVER")) subsidy = 0.05;
        else if (tier.equals("GOLD")) subsidy = 0.10;
        else if (tier.equals("PLATINUM")) subsidy = 0.15;
        
        return (int) Math.floor(price * (1.0 - subsidy));
    }
    
    /**
     * Determines the customer's tier based on "Effective Spending".
     * Cancellations reduce effective spending significantly ($250 penalty per cancel).
     */
    private String getLoyaltyTier(Customer c) {
        int effectiveSpending = c.totalSpent - (c.customerCancellations * 250);
        
        if (effectiveSpending >= 5000) return "PLATINUM";
        if (effectiveSpending >= 2000) return "GOLD";
        if (effectiveSpending >= 500) return "SILVER";
        return "BRONZE";
    }
}