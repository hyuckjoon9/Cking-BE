package kr.co.cking.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;

/**
 * 테스트 JVM 하나에서 MySQL 컨테이너를 한 번만 띄워 여러 테스트 클래스가 나눠 쓴다.
 * 클래스마다 컨테이너를 띄우면 클래스당 약 9초가 들어서(docs/operations/ci-test-time-applied.md 3절) 한 번만 띄우고,
 * 클래스는 자기 전용 데이터베이스(필요하면 전용 계정)를 만들어 격리한다. 컨테이너는 JVM이 끝날 때 Testcontainers가 정리한다.
 * 컨테이너를 재시작하거나 서버 전역 설정을 바꾸는 테스트(Probe)는 이 컨테이너를 쓰지 않는다.
 */
public final class SharedMySql {
    public static final String ROOT_PASSWORD = "test";

    private static GenericContainer<?> container;

    private SharedMySql() {
    }

    /** 공유 컨테이너를 반환한다. 처음 호출될 때 기동한다. */
    public static synchronized GenericContainer<?> container() {
        if (container == null) {
            GenericContainer<?> mysql = new GenericContainer<>("mysql:8.4.10")
                    .withEnv("MYSQL_ROOT_PASSWORD", ROOT_PASSWORD)
                    .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci",
                            "--default-time-zone=+00:00")
                    .withExposedPorts(3306)
                    .waitingFor(Wait.forLogMessage(".*ready for connections.*port: 3306.*", 1)
                            .withStartupTimeout(Duration.ofMinutes(3)));
            mysql.start();
            container = mysql;
        }
        return container;
    }

    /** 공유 컨테이너를 반환하고, 클래스 전용 빈 데이터베이스를 새로 만든다. */
    public static GenericContainer<?> container(String database) {
        GenericContainer<?> mysql = container();
        execute(mysql, "DROP DATABASE IF EXISTS `" + database + "`",
                "CREATE DATABASE `" + database + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        return mysql;
    }

    /** 데이터베이스와 함께 그 데이터베이스만 쓸 수 있는 전용 계정을 만든다. */
    public static GenericContainer<?> container(String database, String user, String password) {
        GenericContainer<?> mysql = container(database);
        execute(mysql, "CREATE USER IF NOT EXISTS '" + user + "'@'%' IDENTIFIED BY '" + password + "'",
                "GRANT ALL PRIVILEGES ON `" + database + "`.* TO '" + user + "'@'%'");
        return mysql;
    }

    private static void execute(GenericContainer<?> mysql, String... statements) {
        String url = "jdbc:mysql://" + mysql.getHost() + ":" + mysql.getMappedPort(3306) + "/?allowPublicKeyRetrieval=true&useSSL=false";
        try (Connection connection = DriverManager.getConnection(url, "root", ROOT_PASSWORD);
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("공유 MySQL 준비 실패: " + e.getMessage(), e);
        }
    }
}
