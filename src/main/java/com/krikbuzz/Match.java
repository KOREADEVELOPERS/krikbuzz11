package com.krikbuzz;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class Match {
  static final String[] OUTCOMES = {"0","0","0","1","1","1","1","2","2","3","4","4","6","W"};
  private final JdbcTemplate db; private final Hub hub; private final Llm llm;
  private final Random rnd = new Random();
  Match(JdbcTemplate db, Hub hub, Llm llm) { this.db = db; this.hub = hub; this.llm = llm; }

  public Map<String,Object> last() {
    var l = db.queryForList("select * from balls order by seq desc limit 1");
    return l.isEmpty() ? null : l.get(0);
  }
  private static int n(Map<String,Object> m, String k) { return ((Number) m.get(k)).intValue(); }

  // state is derived from the last saved ball, so a restart resumes the match
  @Scheduled(fixedRate = 2500)
  public synchronized void bowl() {
    var p = last();
    long seq = 1; int game = 1, inn = 1, balls = 0, runs = 0, wkts = 0, target = 0;
    if (p != null) {
      seq = ((Number) p.get("seq")).longValue() + 1;
      game = n(p,"game"); inn = n(p,"inn"); balls = n(p,"balls"); runs = n(p,"runs"); wkts = n(p,"wkts"); target = n(p,"target");
      if (balls == 120 || wkts == 10 || (inn == 2 && runs >= target)) {
        if (inn == 1) { inn = 2; target = runs + 1; } else { game++; inn = 1; target = 0; }
        balls = runs = wkts = 0;
      }
    }
    String o = OUTCOMES[rnd.nextInt(OUTCOMES.length)];
    balls++;
    if (o.equals("W")) wkts++; else runs += Integer.parseInt(o);
    String text = switch (o) {
      case "W" -> "OUT! The batter has to walk back.";
      case "6" -> "SIX! That is huge.";
      case "4" -> "FOUR! Races to the rope.";
      case "0" -> "Dot ball, good bowling.";
      default -> o + " run(s), good running.";
    };
    db.update("insert into balls values(?,?,?,?,?,?,?,?,?)", seq, game, inn, balls, runs, wkts, target, o, text);
    db.update("update predictions set points = case when pick=? then 10 else 0 end where seq=?", o, seq);
    db.update("delete from balls where seq < ?", seq - 5000);
    var ball = last();
    hub.broadcast("ball", ball);
    // LLM only for big moments (free-tier limits), async so scoring never waits
    if (o.equals("W") || o.equals("6")) enrich(seq, ball);
  }

  private void enrich(long seq, Map<String,Object> ball) {
    CompletableFuture.runAsync(() -> {
      String t = llm.ask("One lively cricket commentary line, max 20 words, no real player names. Ball data: " + ball);
      if (t == null) return;
      db.update("update balls set text=? where seq=?", t.substring(0, Math.min(t.length(), 1000)), seq);
      var updated = new HashMap<>(ball); updated.put("text", t);
      hub.broadcast("ball", updated);
    });
  }

  public synchronized void predict(String name, String pick) {
    long next = last() == null ? 1 : ((Number) last().get("seq")).longValue() + 1;
    db.update("insert into predictions(name,seq,pick) values(?,?,?)", name, next, pick);
  }
}
