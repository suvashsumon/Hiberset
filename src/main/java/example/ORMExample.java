package example;

import core.EntityManager;
import repository.BaseRepository;
import org.h2.jdbcx.JdbcDataSource;
import java.util.List;
import java.util.Optional;

public class ORMExample {
    public static void main(String[] args) {
        // Setup H2 in-memory database
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        dataSource.setPassword("");

        // Initialize Entity Manager
        EntityManager entityManager = new EntityManager(dataSource);

        // Scan for entities (alternatively you can register individual entities)
        entityManager.scanPackage("example");

        // Get repository for User entity
        BaseRepository<User, Long> userRepository = entityManager.getRepository(User.class);

        // Create and save users
        System.out.println("=== Creating Users ===");

        User user1 = new User("john_doe", "john@example.com", 25, "John", "Doe");
        User user2 = new User("jane_smith", "jane@example.com", 30, "Jane", "Smith");

        try {
            user1 = userRepository.save(user1);
            user2 = userRepository.save(user2);

            System.out.println("Saved user1: " + user1);
            System.out.println("Saved user2: " + user2);

        } catch (Exception e) {
            System.err.println("Error saving users: " + e.getMessage());
        }

        // Find by ID
        System.out.println("\n=== Finding Users by ID ===");
        Optional<User> foundUser = userRepository.findById(1L);
        if (foundUser.isPresent()) {
            System.out.println("Found user: " + foundUser.get());
        }

        // Find all users
        System.out.println("\n=== Finding All Users ===");
        List<User> allUsers = userRepository.findAll();
        allUsers.forEach(System.out::println);

        // Update user
        System.out.println("\n=== Updating User ===");
        if (foundUser.isPresent()) {
            User userToUpdate = foundUser.get();
            userToUpdate.setAge(26);
            userToUpdate.setEmail("john.doe.updated@example.com");

            try {
                userRepository.update(userToUpdate);
                System.out.println("Updated user: " + userToUpdate);
            } catch (Exception e) {
                System.err.println("Error updating user: " + e.getMessage());
            }
        }

        // Count users
        System.out.println("\n=== User Count ===");
        System.out.println("Total users: " + userRepository.count());

        // Check if user exists
        System.out.println("\n=== Checking User Existence ===");
        System.out.println("User with ID 1 exists: " + userRepository.existsById(1L));
        System.out.println("User with ID 999 exists: " + userRepository.existsById(999L));

        // Delete user
        System.out.println("\n=== Deleting User ===");
        userRepository.deleteById(2L);
        System.out.println("Deleted user with ID 2");
        System.out.println("Remaining users: " + userRepository.count());

        // Test validation errors
        System.out.println("\n=== Testing Validation ===");
        User invalidUser = new User();
        invalidUser.setUsername("ab"); // Too short
        invalidUser.setEmail("invalid-email"); // Invalid format
        invalidUser.setAge(15); // Too young

        try {
            userRepository.save(invalidUser);
        } catch (Exception e) {
            System.err.println("Validation error (expected): " + e.getMessage());
        }
    }
}