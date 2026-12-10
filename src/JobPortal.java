import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class JobPortal {
    private static final int PORT = 8080;
    private static final int MAX_REQUEST_SIZE = 64 * 1024;
    private final Map<Integer, Job> jobs = new LinkedHashMap<>();
    private int nextId = 1;

    public static void main(String[] args) throws IOException {
        JobPortal portal = new JobPortal();
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/", portal::handleRequest);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Job Portal is running at http://localhost:" + PORT);
        System.out.println("Press Ctrl+C to stop the server.");
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if ("/".equals(path) && "GET".equals(method)) {
            byte[] page = Files.readAllBytes(Paths.get("web", "index.html"));
            sendResponse(exchange, 200, "text/html; charset=utf-8", page);
            return;
        }

        if ("/api/jobs".equals(path)) {
            handleJobsCollection(exchange, method);
            return;
        }

        if (path.startsWith("/api/jobs/")) {
            handleJob(exchange, method, path.substring("/api/jobs/".length()));
            return;
        }

        sendError(exchange, 404, "Page not found.");
    }

    private void handleJobsCollection(HttpExchange exchange, String method) throws IOException {
        if ("GET".equals(method)) {
            sendJson(exchange, 200, jobsToJson(getJobs()));
        } else if ("POST".equals(method)) {
            try {
                Job job = createJob(readForm(exchange));
                sendJson(exchange, 201, jobToJson(job));
            } catch (IllegalArgumentException exception) {
                sendError(exchange, 400, exception.getMessage());
            }
        } else {
            sendError(exchange, 405, "Method not allowed.");
        }
    }

    private void handleJob(HttpExchange exchange, String method, String idText) throws IOException {
        int id;
        try {
            id = Integer.parseInt(idText);
        } catch (NumberFormatException exception) {
            sendError(exchange, 400, "Job ID must be a whole number.");
            return;
        }

        if ("PUT".equals(method)) {
            try {
                Job job = updateJob(id, readForm(exchange));
                if (job == null) {
                    sendError(exchange, 404, "Job not found.");
                } else {
                    sendJson(exchange, 200, jobToJson(job));
                }
            } catch (IllegalArgumentException exception) {
                sendError(exchange, 400, exception.getMessage());
            }
        } else if ("DELETE".equals(method)) {
            if (deleteJob(id)) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
            } else {
                sendError(exchange, 404, "Job not found.");
            }
        } else {
            sendError(exchange, 405, "Method not allowed.");
        }
    }

    private synchronized List<Job> getJobs() {
        return new ArrayList<>(jobs.values());
    }

    private synchronized Job createJob(Map<String, String> fields) {
        Job job = new Job(nextId++, requiredField(fields, "title"), requiredField(fields, "company"),
                requiredField(fields, "location"), requiredField(fields, "description"));
        jobs.put(job.getId(), job);
        return job;
    }

    private synchronized Job updateJob(int id, Map<String, String> fields) {
        Job job = jobs.get(id);
        if (job == null) {
            return null;
        }

        job.setTitle(requiredField(fields, "title"));
        job.setCompany(requiredField(fields, "company"));
        job.setLocation(requiredField(fields, "location"));
        job.setDescription(requiredField(fields, "description"));
        return job;
    }

    private synchronized boolean deleteJob(int id) {
        return jobs.remove(id) != null;
    }

    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        byte[] body;
        try (InputStream input = exchange.getRequestBody();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_REQUEST_SIZE) {
                    throw new IllegalArgumentException("Form submission is too large.");
                }
                output.write(buffer, 0, count);
            }
            body = output.toByteArray();
        }

        Map<String, String> fields = new LinkedHashMap<>();
        String form = new String(body, StandardCharsets.UTF_8);
        for (String pair : form.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8.name());
            String value = parts.length == 2
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name())
                    : "";
            fields.put(key, value);
        }
        return fields;
    }

    private String requiredField(Map<String, String> fields, String name) {
        String value = fields.get(name);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a " + name + ".");
        }
        return value.trim();
    }

    private String jobsToJson(List<Job> listings) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < listings.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(jobToJson(listings.get(i)));
        }
        return json.append(']').toString();
    }

    private String jobToJson(Job job) {
        return "{\"id\":" + job.getId()
                + ",\"title\":\"" + escapeJson(job.getTitle())
                + "\",\"company\":\"" + escapeJson(job.getCompany())
                + "\",\"location\":\"" + escapeJson(job.getLocation())
                + "\",\"description\":\"" + escapeJson(job.getDescription()) + "\"}";
    }

    private String escapeJson(String value) {
        StringBuilder escaped = new StringBuilder();
        for (char character : value.toCharArray()) {
            switch (character) {
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '\b':
                    escaped.append("\\b");
                    break;
                case '\f':
                    escaped.append("\\f");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
            }
        }
        return escaped.toString();
    }

    private void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        sendResponse(exchange, status, "application/json; charset=utf-8",
                json.getBytes(StandardCharsets.UTF_8));
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, "{\"error\":\"" + escapeJson(message) + "\"}");
    }

    private void sendResponse(HttpExchange exchange, int status, String contentType, byte[] body)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
