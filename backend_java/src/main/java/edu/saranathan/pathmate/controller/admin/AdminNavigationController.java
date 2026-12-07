package edu.saranathan.pathmate.controller.admin;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/navigation")
public class AdminNavigationController {

    private final JdbcTemplate jdbc;

    public AdminNavigationController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/locations")
    public ResponseEntity<List<Map<String, Object>>> getLocations() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM locations ORDER BY id ASC"));
    }

    @PostMapping("/locations")
    public ResponseEntity<Map<String, Object>> createLocation(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO locations (name, category, description, latitude, longitude, floor, block, building_code, is_published, is_archived)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, false)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("category"), "Academic"),
                str(body.get("description"), ""),
                num(body.get("latitude")),
                num(body.get("longitude")),
                str(body.get("floor"), "Ground"),
                str(body.get("block"), ""),
                str(body.get("building_code"), ""),
                !Boolean.FALSE.equals(body.get("is_published"))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/locations/{id}")
    public ResponseEntity<Map<String, Object>> updateLocation(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE locations SET
                    name = COALESCE(?, name),
                    category = COALESCE(?, category),
                    description = COALESCE(?, description),
                    latitude = COALESCE(?, latitude),
                    longitude = COALESCE(?, longitude),
                    floor = COALESCE(?, floor),
                    block = COALESCE(?, block),
                    building_code = COALESCE(?, building_code),
                    updated_at = NOW()
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), null), str(body.get("category"), null), str(body.get("description"), null),
                num(body.get("latitude")), num(body.get("longitude")),
                str(body.get("floor"), null), str(body.get("block"), null),
                str(body.get("building_code"), null), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Location not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/locations/{id}/toggle-publish")
    public ResponseEntity<Map<String, Object>> togglePublish(@PathVariable int id) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE locations SET is_published = NOT COALESCE(is_published, true) WHERE id = ? RETURNING *",
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Location not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/locations/{id}/toggle-archive")
    public ResponseEntity<Map<String, Object>> toggleArchive(@PathVariable int id) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE locations SET is_archived = NOT COALESCE(is_archived, false) WHERE id = ? RETURNING *",
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Location not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/locations/{id}")
    public ResponseEntity<Map<String, Object>> deleteLocation(@PathVariable int id) {
        jdbc.update("DELETE FROM locations WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/graph")
    public ResponseEntity<Map<String, Object>> getNavigationGraph() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "nodes", jdbc.queryForList("SELECT * FROM map_nodes ORDER BY node_key ASC"),
                "edges", jdbc.queryForList("SELECT * FROM map_edges ORDER BY id ASC"),
                "entrances", jdbc.queryForList("SELECT * FROM building_entrances ORDER BY id ASC"),
                "obstacles", jdbc.queryForList("SELECT * FROM campus_obstacles ORDER BY id ASC")
        ));
    }

    @PostMapping("/nodes")
    public ResponseEntity<Map<String, Object>> createNode(@RequestBody Map<String, Object> body) {
        String nodeKey = str(body.get("node_key"), "node_" + System.currentTimeMillis());
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO map_nodes (node_key, name, latitude, longitude, node_type, is_accessible)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                nodeKey,
                str(body.get("name"), str(body.get("label"), "Path Node")),
                num(body.get("latitude")),
                num(body.get("longitude")),
                str(body.get("node_type"), "waypoint"),
                !Boolean.FALSE.equals(body.get("is_accessible"))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/nodes/{id}")
    public ResponseEntity<Map<String, Object>> updateNode(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE map_nodes SET
                    name = COALESCE(?, name),
                    latitude = COALESCE(?, latitude),
                    longitude = COALESCE(?, longitude),
                    node_type = COALESCE(?, node_type),
                    is_accessible = COALESCE(?, is_accessible)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), str(body.get("label"), null)),
                num(body.get("latitude")), num(body.get("longitude")),
                str(body.get("node_type"), null),
                body.get("is_accessible") instanceof Boolean b ? b : null, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Node not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/nodes/{id}")
    public ResponseEntity<Map<String, Object>> deleteNode(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT node_key FROM map_nodes WHERE id = ?", id);
        if (!rows.isEmpty()) {
            String key = String.valueOf(rows.get(0).get("node_key"));
            jdbc.update("DELETE FROM map_edges WHERE source_node_key = ? OR target_node_key = ?", key, key);
        }
        jdbc.update("DELETE FROM map_nodes WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/edges")
    public ResponseEntity<Map<String, Object>> createEdge(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO map_edges (source_node_key, target_node_key, segment_type, distance_meters, is_accessible, is_active)
                VALUES (?, ?, ?, ?, ?, true)
                RETURNING *
                """,
                str(body.get("source_node_key"), ""),
                str(body.get("target_node_key"), ""),
                str(body.get("segment_type"), "footpath"),
                num(body.get("distance_meters")),
                !Boolean.FALSE.equals(body.get("is_accessible"))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @DeleteMapping("/edges/{id}")
    public ResponseEntity<Map<String, Object>> deleteEdge(@PathVariable int id) {
        jdbc.update("DELETE FROM map_edges WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/entrances")
    public ResponseEntity<Map<String, Object>> upsertEntrance(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO building_entrances (location_id, building_code, entrance_name, latitude, longitude, node_key, is_primary, is_accessible)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                body.get("location_id"),
                str(body.get("building_code"), ""),
                str(body.get("entrance_name"), "Main Entrance"),
                num(body.get("latitude")),
                num(body.get("longitude")),
                str(body.get("node_key"), ""),
                !Boolean.FALSE.equals(body.get("is_primary")),
                !Boolean.FALSE.equals(body.get("is_accessible"))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }

    private static Double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : null;
    }
}
