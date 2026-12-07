package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.service.GeminiService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class NavigationController {

    private final JdbcTemplate jdbc;
    private final GeminiService geminiService;

    public NavigationController(JdbcTemplate jdbc, GeminiService geminiService) {
        this.jdbc = jdbc;
        this.geminiService = geminiService;
    }

    @GetMapping("/campus-blocks")
    public ResponseEntity<List<Map<String, Object>>> getCampusBlocks() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM campus_blocks ORDER BY id ASC"));
    }

    @GetMapping("/campus-blocks/{svgId}")
    public ResponseEntity<Map<String, Object>> getCampusBlock(@PathVariable String svgId) {
        List<Map<String, Object>> blocks = jdbc.queryForList("SELECT * FROM campus_blocks WHERE svg_id = ?", svgId);
        if (blocks.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Campus block not found"));
        }
        Map<String, Object> block = blocks.get(0);
        List<Map<String, Object>> floors = jdbc.queryForList(
                "SELECT * FROM block_floor_details WHERE block_id = ? ORDER BY id ASC",
                block.get("id")
        );
        block.put("floors", floors);
        return ResponseEntity.ok(block);
    }

    @GetMapping("/locations")
    public ResponseEntity<List<Map<String, Object>>> getLocations() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                """
                SELECT * FROM locations
                WHERE is_published = true AND (is_archived = false OR is_archived IS NULL)
                ORDER BY category ASC, name ASC
                """
        );
        Set<String> seen = new HashSet<>();
        List<Map<String, Object>> deduped = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Object rawKey = r.get("name") != null ? r.get("name")
                    : (r.get("building_code") != null ? r.get("building_code") : r.get("id"));
            String key = rawKey == null ? "" : String.valueOf(rawKey).trim().toLowerCase();
            if (!key.isEmpty() && seen.add(key)) {
                deduped.add(r);
            }
        }
        return ResponseEntity.ok(deduped);
    }

    @GetMapping("/routing/graph")
    public ResponseEntity<Map<String, Object>> getRoutingGraph() {
        List<Map<String, Object>> nodes = jdbc.queryForList("SELECT * FROM map_nodes ORDER BY node_key ASC");
        List<Map<String, Object>> edges = jdbc.queryForList("SELECT * FROM map_edges WHERE is_active = true ORDER BY id ASC");
        List<Map<String, Object>> entrances = jdbc.queryForList(
                "SELECT e.*, l.name AS building_name FROM building_entrances e LEFT JOIN locations l ON e.location_id = l.id ORDER BY e.id ASC"
        );
        List<Map<String, Object>> obstacles = jdbc.queryForList("SELECT * FROM campus_obstacles WHERE is_active = true ORDER BY id ASC");
        return ResponseEntity.ok(Map.of(
                "success", true,
                "nodes", nodes,
                "edges", edges,
                "entrances", entrances,
                "obstacles", obstacles
        ));
    }

    @GetMapping("/bus-routes/today")
    public ResponseEntity<List<Map<String, Object>>> getTodayBusRoutes() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM bus_routes WHERE COALESCE(is_archived, false) = false ORDER BY id DESC"
        ));
    }

    @GetMapping("/bus-routes/archive")
    public ResponseEntity<List<Map<String, Object>>> getArchivedBusRoutes() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM bus_routes WHERE is_archived = true ORDER BY id DESC"
        ));
    }

    @PostMapping("/ai/navigate")
    public ResponseEntity<Map<String, Object>> aiNavigate(@RequestBody Map<String, Object> body) {
        String query = body.get("query") != null ? String.valueOf(body.get("query")) : "";
        List<Map<String, Object>> locations = jdbc.queryForList(
                "SELECT name FROM locations WHERE COALESCE(is_published, true) = true"
        );
        List<String> names = locations.stream().map(r -> String.valueOf(r.get("name"))).toList();
        Map<String, Object> parsed = geminiService.parseNavigationQuery(query, names);
        return ResponseEntity.ok(Map.of("success", true, "navigation", parsed));
    }
}
