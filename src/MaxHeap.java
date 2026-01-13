import java.util.ArrayList;

public class MaxHeap {

    // --- Class Fields ---

    // 1. The actual heap data structure.
    // We use an ArrayList to represent the binary tree (Root at 0, Left at 2i+1, Right at 2i+2).
    private ArrayList<Freelancer> heapList;

    // 2. Index Map for O(1) Lookups.
    // This is critical for the 'updateFreelancer' method. 
    // It tracks where every freelancer lives in the 'heapList' (ID -> Array Index).
    // Without this, updating a specific user would require an O(n) search.
    private HashTable<String, Integer> indexMap;

    // --- Constructor ---

    /**
     * Initializes an empty MaxHeap and the associated Index Map.
     */
    public MaxHeap() {
        this.heapList = new ArrayList<>();
        this.indexMap = new HashTable<>();
    }

    // --- A. Public API ---

    /**
     * Inserts a new freelancer into the heap.
     * Time Complexity: O(log n)
     */
    public void insert(Freelancer freelancer) {
        // 1. Add to the end of the list (maintaining complete tree property)
        heapList.add(freelancer);
        int newIndex = heapList.size() - 1;

        // 2. Register the position in the Index Map
        indexMap.put(freelancer.getID(), newIndex);

        // 3. Bubble up the new element to its correct position
        siftUp(newIndex);
    }

    /**
     * Removes and returns the highest-scoring freelancer (Root).
     * Time Complexity: O(log n)
     */
    public Freelancer extractMax() {
        if (isEmpty()) {
            return null;
        }

        // 1. Capture the root (maximum element)
        Freelancer max = heapList.get(0);

        // 2. Remove the last element to fill the gap at the root
        Freelancer last = heapList.remove(heapList.size() - 1);

        // 3. Remove the extracted freelancer from the map
        indexMap.remove(max.getID());

        // If the heap is not empty, we must re-order it
        if (!isEmpty()) {
            // 4. Move the last element to the root
            heapList.set(0, last);
            
            // 5. IMPORTANT: Update the map to reflect the move
            indexMap.put(last.getID(), 0);

            // 6. Bubble down the misplaced element
            siftDown(0);
        }
        
        return max;
    }

    /**
     * Updates the position of a freelancer after their score changes.
     * This is the most critical method for the project's dynamic ranking.
     * Time Complexity: O(log n) (Lookup is O(1), Sifting is O(log n))
     */
    public void updateFreelancer(String freelancerID) {
        // 1. Find exactly where the freelancer is in the array using the Map
        Integer index = indexMap.get(freelancerID);

        // Edge Case: Freelancer might have changed services and is no longer in this heap
        if (index == null) {
            return;
        }

        // 2. We don't know if the score increased or decreased.
        // Calling both is safe; only the necessary one will execute.
        siftUp(index);   // If score increased
        siftDown(index); // If score decreased
    }


    // --- B. Internal Engines (Sifting Logic) ---

    /**
     * Moves an element up the tree as long as it is "better" than its parent.
     */
    private void siftUp(int index) {
        while (index > 0) {
            int parentIndex = (index - 1) / 2;
            
            // Check strict MaxHeap property based on project rules
            if (isBetterThan(index, parentIndex)) {
                swap(index, parentIndex);
                index = parentIndex; // Move pointer up
            } else {
                break; // Position is correct
            }
        }
    }

    /**
     * Moves an element down the tree as long as it is "worse" than its children.
     */
    private void siftDown(int index) {
        int leftChildIndex;
        
        // Loop while there is at least a left child
        while ((leftChildIndex = 2 * index + 1) < heapList.size()) {
            int rightChildIndex = leftChildIndex + 1;
            int betterChildIndex = leftChildIndex; // Assume left is better initially

            // 1. If Right Child exists AND is better than Left Child
            if (rightChildIndex < heapList.size() && 
                isBetterThan(rightChildIndex, leftChildIndex)) {
                betterChildIndex = rightChildIndex;
            }

            // 2. If the current node is NOT better than the best child, swap them
            if (isBetterThan(betterChildIndex, index)) {
                swap(index, betterChildIndex);
                index = betterChildIndex; // Move pointer down
            } else {
                break; // Position is correct
            }
        }
    }

    // --- C. Helper Methods ---

    /**
     * Determines priority based on Project Rules:
     * 1. Higher Composite Score wins.
     * 2. If scores are equal, Lower Lexicographical ID wins.
     */
    private boolean isBetterThan(int index1, int index2) {
        Freelancer f1 = heapList.get(index1);
        Freelancer f2 = heapList.get(index2);

        long score1 = f1.getCompositeScore();
        long score2 = f2.getCompositeScore();

        if (score1 > score2) return true;
        if (score1 < score2) return false;
        
        // Tie-Breaker: "f1 < f2" means f1 has a smaller (better) ID
        return f1.getID().compareTo(f2.getID()) < 0;
    }


    /**
     * Swaps two elements in the list.
     * CRITICAL: This must update BOTH the 'heapList' AND the 'indexMap'.
     * Failing to update the map here breaks the O(1) lookup logic.
     */
    private void swap(int i, int j) {
        // 1. Get elements
        Freelancer freelancer_i = heapList.get(i);
        Freelancer freelancer_j = heapList.get(j);

        // 2. Swap in the List
        heapList.set(i, freelancer_j);
        heapList.set(j, freelancer_i);

        // 3. Update the Map to reflect new indices
        indexMap.put(freelancer_i.getID(), j); 
        indexMap.put(freelancer_j.getID(), i); 
    }

    // --- D. Utility Methods ---

    public boolean isEmpty() {
        return heapList.isEmpty();
    }

    public int getSize() {
        return heapList.size();
    }

    public Freelancer getFreelancerAtIndex(int index) {
        if (index < 0 || index >= heapList.size()) {
            return null;
        }
        return heapList.get(index);
    }

    // --- E. Advanced Operations (Project Requirements) ---

    /**
     * Reorders the entire heap structure in O(n) time.
     * Used at the end of the month when many scores change simultaneously.
     * This is much faster than calling insert() for every element (O(n log n)).
     */
    public void rebuildHeap() {
        if (isEmpty()) {
            return;
        }
        
        // Start from the last non-leaf node and sift down backwards to the root.
        // This ensures every subtree satisfies the heap property.
        int lastNonLeafIndex = (heapList.size() / 2) - 1;
        for (int i = lastNonLeafIndex; i >= 0; i--) {
            siftDown(i);
        }
    }

    /**
     * Removes a specific freelancer from the middle of the heap.
     * Used when a freelancer changes their service type.
     * Time Complexity: O(log n)
     */
    public boolean remove(String freelancerID) {
        // 1. Find location
        Integer index = indexMap.get(freelancerID);

        if (index == null) {
            return false;
        }

        int lastIndex = heapList.size() - 1;
        Freelancer lastElement = heapList.remove(lastIndex); // Remove the last item
        indexMap.remove(freelancerID); // Remove target from map

        // Edge Case: If we were trying to remove the last element, we are done
        if (index == lastIndex) {
            return true;
        }

        // 2. Move the last element to the hole left by the removed element
        heapList.set(index, lastElement);
        indexMap.put(lastElement.getID(), index); // Update map

        // 3. Fix the heap property (it could move up OR down)
        siftUp(index);
        siftDown(index);
        
        return true;
    }
}