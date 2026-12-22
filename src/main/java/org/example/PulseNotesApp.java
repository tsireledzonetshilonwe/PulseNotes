package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Entity
@Table(name = "notes")
class Note {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public String title;

    @Column(nullable = false, length = 8000)
    public String rawText;

    @Column(nullable = false, length = 2000)
    public String summary;

    @Column(nullable = false)
    public String createdAt;
}

@Entity
@Table(name = "action_items")
class ActionItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public Long noteId;
    public String noteTitle;

    @Column(nullable = false, length = 1000)
    public String task;

    @Column(nullable = false)
    public String owner;

    @Column(nullable = false)
    public String dueDate;

    @Column(nullable = false)
    public String priority;

    @Column(nullable = false)
    public String category;

    @Column(nullable = false)
    public String status = "Open";
}

interface NoteRepository extends JpaRepository<Note, Long> {}
interface ActionItemRepository extends JpaRepository<ActionItem, Long> {}

@Service
class GeminiService {
    @Value("${gemini.api.key:}")
    private String apiKey;

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public JsonNode analyzeNote(String rawText) throws Exception {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("GEMINI_API_KEY environment variable is not set.");
        }

        String today = LocalDate.now().toString();
        String prompt = """
            Today's date is %s.
            Analyse the following messy note, meeting transcript, or voice-note dump.
            Return ONLY valid JSON matching this exact structure:
            {
              "title": "Short 3 to 6 word title",
              "summary": "Concise 2 to 3 sentence summary",
              "action_items": [
                {
                  "task": "Clear action item description",
                  "owner": "Person responsible, or exactly 'Unassigned' if not stated",
                  "due_date": "Due date if stated, or exactly 'No due date' if not stated",
                  "priority": "High, Medium, or Low",
                  "category": "Short label like Studies, Work, Project, Personal"
                }
              ]
            }

            NOTE TEXT:
            %s
            """.formatted(today, rawText);

        Map<String, Object> body = Map.of(
            "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
            "generationConfig", Map.of(
                "responseMimeType", "application/json",
                "temperature", 0.2
            )
        );

        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=" + apiKey;
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Gemini API error (" + response.statusCode() + "): " + response.body());
        }

        JsonNode root = mapper.readTree(response.body());
        String jsonText = root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
        return mapper.readTree(jsonText);
    }
}

@RestController
@RequestMapping("/api")
class PulseNotesController {
    private final NoteRepository noteRepo;
    private final ActionItemRepository itemRepo;
    private final GeminiService geminiService;

    PulseNotesController(NoteRepository noteRepo, ActionItemRepository itemRepo, GeminiService geminiService) {
        this.noteRepo = noteRepo;
        this.itemRepo = itemRepo;
        this.geminiService = geminiService;
    }

    @PostMapping("/notes")
    public ResponseEntity<?> createNote(@RequestBody Map<String, String> payload) {
        String text = Optional.ofNullable(payload.get("text")).orElse("").trim();
        if (text.length() < 10) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please paste at least 10 characters."));
        }

        try {
            JsonNode analysis = geminiService.analyzeNote(text);
            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

            Note note = new Note();
            note.title = analysis.path("title").asText("Untitled Note");
            note.summary = analysis.path("summary").asText("");
            note.rawText = text;
            note.createdAt = now;
            note = noteRepo.save(note);

            for (JsonNode node : analysis.path("action_items")) {
                ActionItem item = new ActionItem();
                item.noteId = note.id;
                item.noteTitle = note.title;
                item.task = node.path("task").asText("");
                item.owner = node.path("owner").asText("Unassigned");
                item.dueDate = node.path("due_date").asText("No due date");
                item.priority = node.path("priority").asText("Medium");
                item.category = node.path("category").asText("General");
                item.status = "Open";
                itemRepo.save(item);
            }

            return ResponseEntity.status(201).body(Map.of("id", note.id));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "AI processing failed: " + e.getMessage()));
        }
    }

    @GetMapping("/dashboard")
    public Map<String, Object> getDashboard(
            @RequestParam(defaultValue = "All") String status,
            @RequestParam(defaultValue = "All") String priority,
            @RequestParam(defaultValue = "") String q
    ) {
        List<Note> notes = noteRepo.findAll();
        notes.sort((a, b) -> Long.compare(b.id, a.id));

        String search = q.trim().toLowerCase();
        Map<String, Integer> prioOrder = Map.of("High", 0, "Medium", 1, "Low", 2);

        List<ActionItem> items = itemRepo.findAll().stream()
            .filter(i -> status.equals("All") || i.status.equalsIgnoreCase(status))
            .filter(i -> priority.equals("All") || i.priority.equalsIgnoreCase(priority))
            .filter(i -> search.isEmpty()
                || i.task.toLowerCase().contains(search)
                || i.owner.toLowerCase().contains(search)
                || i.category.toLowerCase().contains(search)
                || (i.noteTitle != null && i.noteTitle.toLowerCase().contains(search)))
            .sorted(Comparator
                .comparing((ActionItem i) -> i.status.equals("Open") ? 0 : 1)
                .thenComparing(i -> prioOrder.getOrDefault(i.priority, 2))
                .thenComparing(i -> -i.id))
            .toList();

        return Map.of("notes", notes, "action_items", items);
    }

    @PatchMapping("/items/{id}/toggle")
    public ResponseEntity<?> toggleItem(@PathVariable Long id) {
        return itemRepo.findById(id)
            .map(item -> {
                item.status = item.status.equals("Open") ? "Done" : "Open";
                itemRepo.save(item);
                return ResponseEntity.ok(Map.of("id", item.id, "status", item.status));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<?> deleteItem(@PathVariable Long id) {
        itemRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", id));
    }
}
