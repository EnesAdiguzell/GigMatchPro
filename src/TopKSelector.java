import java.util.ArrayList;

public class TopKSelector {

    private MaxHeap heap;

    public TopKSelector(MaxHeap heap) {
        this.heap = heap;
    }

    /**
     * Selects the top 'k' eligible freelancers without modifying the original heap structure.
     * Checks for availability, platform bans, and customer blacklists.
     */
    public ArrayList<Freelancer> getTopKAvailable(int k, Customer customer) {
        ArrayList<Freelancer> result = new ArrayList<>();
        if (heap.isEmpty() || k <= 0) return result;

        // Holds indices of potential candidates from the heap.
        // We use this list to traverse the heap virtually.
        ArrayList<Integer> candidates = new ArrayList<>();
        candidates.add(0); // Start with the root

        // Loop until we find 'k' freelancers or run out of candidates
        while (!candidates.isEmpty() && result.size() < k) {
            // 1. Find the index with the best score within the current candidates list
            int bestCandidateIndex = 0; 
            for (int i = 1; i < candidates.size(); i++) {
                // Compare using MaxHeap logic
                if (isBetter(candidates.get(i), candidates.get(bestCandidateIndex))) {
                    bestCandidateIndex = i;
                }
            }

            // 2. Remove the best candidate from the list to process it
            int heapIndex = candidates.remove(bestCandidateIndex);
            Freelancer f = heap.getFreelancerAtIndex(heapIndex);

            // 3. Check eligibility based on project rules:
            // - Must be available
            // - Must not be banned from the platform
            // - Must not be on this specific customer's blacklist
            boolean isEligible = f.isAvailable && 
                                 !f.isPlatformBlacklisted && 
                                 customer.personalBlacklist.get(f.getID()) == null;

            if (isEligible) {
                result.add(f);
            }

            // 4. Add the children of this node to the candidates list.
            // This ensures we explore the next highest potential nodes.
            int leftChild = 2 * heapIndex + 1;
            int rightChild = 2 * heapIndex + 2;

            if (leftChild < heap.getSize()) candidates.add(leftChild);
            if (rightChild < heap.getSize()) candidates.add(rightChild);
        }

        return result;
    }

    /**
     * Compares two nodes based on MaxHeap logic.
     * Primary: Higher Composite Score is better.
     * Secondary: Lower ID (lexicographically) is better.
     */
    private boolean isBetter(int index1, int index2) {
        Freelancer f1 = heap.getFreelancerAtIndex(index1);
        Freelancer f2 = heap.getFreelancerAtIndex(index2);

        long score1 = f1.getCompositeScore();
        long score2 = f2.getCompositeScore();

        if (score1 > score2) return true;
        if (score1 < score2) return false;

        // If scores are tied, the smaller ID wins
        return f1.getID().compareTo(f2.getID()) < 0;
    }
}