import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Locale;

public class Main {

    public static void main(String[] args) {
        // Set the locale to US to ensure consistent number formatting (e.g., using dots like 5.0)
        Locale.setDefault(Locale.US); 

        // Check if the correct number of arguments (input and output paths) is provided
        if (args.length != 2) {
            System.err.println("Usage: java Main <input_file> <output_file>");
            System.exit(1);
        }

        String inputFile = args[0];
        String outputFile = args[1];

        // Initialize the main logic class which acts as the "brain" of the system
        GigMatchPro gigMatchPro = new GigMatchPro();

        // Use try-with-resources to safely handle file reading and writing
        try (BufferedReader reader = new BufferedReader(new FileReader(inputFile));
             BufferedWriter writer = new BufferedWriter(new FileWriter(outputFile))) {

            String line;
            // Read the input file line by line
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                
                // Skip empty lines
                if (line.isEmpty()) {
                    continue;
                }
                
                // Pass the command line to the GigMatchPro instance for processing
                gigMatchPro.processCommand(line, writer);
            }

        } catch (IOException e) {
            // Handle any errors that occur during file operations
            System.err.println("Error reading/writing files: " + e.getMessage());
            e.printStackTrace();
        }
    }
}