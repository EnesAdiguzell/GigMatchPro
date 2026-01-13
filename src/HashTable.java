import java.util.Iterator;
import java.util.LinkedList;

/**
 * A generic HashTable implementation using Separate Chaining.
 * It uses Java's LinkedList for chains and handles collisions efficiently.
 */
public class HashTable<K, V> {

    /**
     * Represents a key-value pair stored in the chains.
     */
    private class Node {
        K key;
        V value;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    // --- Fields ---

    private LinkedList<Node>[] table; // The array of chains (buckets)
    private int size;                 // Total number of elements (n)
    private int capacity;             // Current array size (m)

    // Standard load factor to balance time and space complexity
    private static final double MAX_LOAD_FACTOR = 0.75;
    
    // Initial capacity (using a prime number helps reduce collisions)
    private static final int DEFAULT_CAPACITY = 31;

    // --- Constructors ---

    public HashTable() {
        this(DEFAULT_CAPACITY);
    }

    @SuppressWarnings("unchecked")
    public HashTable(int initialCapacity) {
        this.capacity = initialCapacity;
        this.size = 0;
        this.table = new LinkedList[capacity];
        
        // Initialize every bucket with an empty LinkedList
        for (int i = 0; i < capacity; i++) {
            table[i] = new LinkedList<>();
        }
    }

    // --- Hash Function ---

    /**
     * Computes the table index for a given key.
     * Uses bitwise AND to ensure the result is always positive.
     */
    private int hash(K key) {
        return (key.hashCode() & 0x7FFFFFFF) % capacity;
    }

    // --- Main Operations ---

    /**
     * Inserts or updates a key-value pair.
     */
    public void put(K key, V value) {
        int index = hash(key);
        LinkedList<Node> chain = table[index];

        // Check if the key already exists; update if found
        for (Node node : chain) {
            if (node.key.equals(key)) {
                node.value = value; 
                return;
            }
        }

        // Key is new, add it to the chain
        chain.add(new Node(key, value));
        size++;

        // Check load factor and resize if necessary
        if ((double) size / capacity > MAX_LOAD_FACTOR) {
            rehash();
        }
    }

    /**
     * Retrieves the value associated with the key, or null if not found.
     */
    public V get(K key) {
        int index = hash(key);
        LinkedList<Node> chain = table[index];

        for (Node node : chain) {
            if (node.key.equals(key)) {
                return node.value;
            }
        }
        
        return null;
    }

    /**
     * Removes the key-value pair from the table safely using an iterator.
     */
    public V remove(K key) {
        int index = hash(key);
        LinkedList<Node> chain = table[index];

        // Use Iterator to safely remove elements while traversing
        Iterator<Node> iterator = chain.iterator();
        while (iterator.hasNext()) {
            Node node = iterator.next();
            if (node.key.equals(key)) {
                iterator.remove();
                size--;
                return node.value; // Return the removed value
            }
        }

        return null; // Key not found
    }

    // --- Resizing ---

    /**
     * Increases the table capacity and re-inserts all elements.
     * This maintains O(1) average performance as the table grows.
     */
    @SuppressWarnings("unchecked")
    private void rehash() {
        LinkedList<Node>[] oldTable = this.table;
        
        // Calculate new capacity (next prime number after double size)
        int newCapacity = getNextPrime(this.capacity * 2);
        
        this.capacity = newCapacity;
        this.table = new LinkedList[newCapacity];
        this.size = 0; // Reset size because put() will increment it
        
        for (int i = 0; i < newCapacity; i++) {
            table[i] = new LinkedList<>();
        }

        // Re-insert all nodes into the new table
        for (LinkedList<Node> chain : oldTable) {
            for (Node node : chain) {
                put(node.key, node.value);
            }
        }
    }

    // --- Helper Methods ---

    public int getSize() {
        return size;
    }

    /**
     * Finds the next prime number greater than or equal to the input.
     */
    private int getNextPrime(int number) {
        if (number % 2 == 0) {
            number++;
        }
        while (!isPrime(number)) {
            number += 2;
        }
        return number;
    }

    /**
     * Checks if a number is prime.
     */
    private boolean isPrime(int number) {
        if (number <= 1) return false;
        if (number <= 3) return true;
        if (number % 2 == 0 || number % 3 == 0) return false;
        
        for (int i = 5; i * i <= number; i = i + 6) {
            if (number % i == 0 || number % (i + 2) == 0)
                return false;
        }
        return true;
    }
}