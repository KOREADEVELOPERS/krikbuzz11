package com.krikbuzz;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.*;

@Component
public class Hub extends TextWebSocketHandler {
  private final Map<String, WebSocketSession> fans = new ConcurrentHashMap<>();
  private final JdbcTemplate db;
  private final ObjectMapper json;
  Hub(JdbcTemplate db, ObjectMapper json) { this.db = db; this.json = json; }

  @Override public void afterConnectionEstablished(WebSocketSession s) {
    // thread-safe wrapper with send timeout and buffer limit, so a slow fan is dropped
    var safe = new ConcurrentWebSocketSessionDecorator(s, 3000, 512 * 1024);
    fans.put(s.getId(), safe);   // join live first, then replay: no gap (client removes duplicates)
    long after = 0;
    try { after = Long.parseLong(s.getUri().getQuery().replace("after=", "")); } catch (Exception ignored) {}
    var missed = db.queryForList("select * from (select * from balls where seq>? order by seq desc limit 300) t order by seq", after);
    missed.forEach(b -> send(safe, "ball", b));
  }
  @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus c) { fans.remove(s.getId()); }

  public void broadcast(String type, Object data) { fans.values().parallelStream().forEach(s -> send(s, type, data)); }

  private void send(WebSocketSession s, String type, Object data) {
    try { s.sendMessage(new TextMessage(json.writeValueAsString(Map.of("type", type, "data", data)))); }
    catch (Exception e) { fans.remove(s.getId()); }
  }
}
