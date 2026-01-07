package de.cit.intelliform;

import org.infinispan.Cache;
import org.infinispan.manager.EmbeddedCacheManager;

import javax.transaction.SystemException;
import javax.transaction.TransactionManager;
import java.security.SecureRandom;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class Main {

    private static Cache<String, Message> cache;
    private static final SecureRandom random = new SecureRandom();
    private static final String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    public static void main(String[] args) throws SQLException {
        testInsert();
    }

    private static void testInsert() throws SQLException {
        String host = System.getProperty("hostName", "192.168.1.193");
        String databaseName = System.getProperty("databaseName", "jdbc_store_bug");
        String databaseUser = System.getProperty("databaseUser", "infinispan");
        String databasePassword = System.getProperty("databasePassword", "infinispan");
        String databaseType = System.getProperty("databaseType", "mariadb");
        String driverClassName = System.getProperty("driverClassName", "org.mariadb.jdbc.Driver");
        String jdbcUrl = String.format("jdbc:%s://%s:3306/%s?useSSL=false", databaseType, host, databaseName);

        EmbeddedCacheManager manager = CacheManagerConfig.getManager(jdbcUrl, databaseUser, databasePassword, driverClassName);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            manager.stop();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("HH:mm:ss.SSS");
            System.out.println("Shutdown Hook is running ! " + simpleDateFormat.format(new Date(System.currentTimeMillis())));
        }));

        cache = manager.getCache(CacheManagerConfig.TEST_CACHE);

        try {
            System.out.println("wait for other cluster members....");
            Thread.sleep(6000);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }

        final Connection connection = DriverManager.getConnection(jdbcUrl, databaseUser, databasePassword);
        createTestMessages(connection);

        writeAllKeysInCache();

        System.exit(0);
    }

    private static void createTestMessages(Connection connection) throws SQLException {
        for (int i = 0; i < 10; i++) {
            final String uuid = UUID.randomUUID().toString();
            final String randomMessage = getRandomMessage();
            Message message = new Message(randomMessage);
            addMessage(uuid, message);

            System.out.println("added message with id: " + uuid);

            final boolean exists = existsById(connection, uuid);
            if (!exists) {
                System.out.println("ATTENTION: Message with id " + uuid + " does not exist in the database!!!");
            }
            System.out.println();
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private static void addMessage(String id, Message message) {
        final TransactionManager transactionManager = cache.getAdvancedCache().getTransactionManager();
        try {
            transactionManager.begin();
            final Message before = cache.get(id);
            if (before == null) {
                final Message remove = cache.remove(id);
            }
            cache.put(id, message);
            transactionManager.commit();
        } catch (Exception e) {
            try {
                transactionManager.rollback();
            } catch (SystemException ex) {
                throw new RuntimeException(ex);
            }
            throw new RuntimeException(e);
        }
    }

    private static boolean existsById(Connection connection, String id) throws SQLException {
        String sql = "SELECT 1 FROM if_test_cache WHERE ID_COLUMN = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void writeAllKeysInCache() {
        System.out.println();
        System.out.println("complete cache size: " + cache.size());
        System.out.println("all entries in cache:");
        cache.keySet().forEach(key -> {
            System.out.println("key: " + key);
        });
    }

    private static String getRandomMessage() {
        return random.ints(10, 0, chars.length())
                .mapToObj(chars::charAt)
                .collect(StringBuilder::new, StringBuilder::append, StringBuilder::append)
                .toString();
    }
}