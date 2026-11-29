import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import org.h2.tools.Server;

public final class DbServer {
  public static void main(String[] args) throws Exception {
    String user = System.getenv().getOrDefault("DB_USER", "sa");
    String password = System.getenv().getOrDefault("DB_PASSWORD", "conta-local");
    if (args.length > 0 && args[0].equals("health")) {
      try (var conn =
              DriverManager.getConnection("jdbc:h2:tcp://localhost:9092/./conta", user, password);
          var statement = conn.createStatement()) {
        statement.execute("SELECT 1");
      }
      return;
    }
    Path data = Path.of(System.getenv().getOrDefault("DATA_DIR", "/data")).toAbsolutePath();
    Files.createDirectories(data);
    try (var ignored =
        DriverManager.getConnection("jdbc:h2:file:" + data.resolve("conta"), user, password)) {}
    Server tcp =
        Server.createTcpServer(
                "-tcp", "-tcpAllowOthers", "-tcpPort", "9092", "-baseDir", data.toString())
            .start();
    try {
      Server web =
          Server.createWebServer(
                  "-web",
                  "-webAllowOthers",
                  "-webPort",
                  "8082",
                  "-webAdminPassword",
                  org.h2.server.web.WebServer.encodeAdminPassword(
                      System.getenv()
                          .getOrDefault("H2_CONSOLE_ADMIN_PASSWORD", "console-local-2026")),
                  "-properties",
                  "null")
              .start();
      Runtime.getRuntime()
          .addShutdownHook(
              new Thread(
                  () -> {
                    web.stop();
                    tcp.stop();
                  }));
      System.out.println("H2 TCP pronto em 9092; Console em 8082.");
    } catch (Exception e) {
      tcp.stop();
      throw e;
    }
  }
}