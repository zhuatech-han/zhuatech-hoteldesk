// 知华科技 · https://www.zhuatech.cn/ · 商业授权微信 zhuatech / zhuatech2
package cn.zhuatech.hoteldesk;

import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class Reservations {
  final Accounts accounts;
  final JdbcTemplate db;
  static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
  static final String MEMBER = "id,title,phone,state,discount,balance,points,rev,generation";

  Reservations(Accounts accounts, JdbcTemplate db) {
    this.accounts = accounts;
    this.db = db;
  }

  static void valid(boolean b, String msg) {
    if (!b) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
  }

  static void conflict(boolean b, String msg) {
    if (!b) throw new ResponseStatusException(HttpStatus.CONFLICT, msg);
  }

  static void allowed(boolean b) {
    if (!b) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权办理该操作");
  }

  static String str(Map<String, Object> m, String k) {
    return Objects.toString(m.get(k), "");
  }

  static int n(Map<String, Object> m, String k) {
    return ((Number) m.get(k)).intValue();
  }

  static long amount(Map<String, Object> m, String k) {
    return ((Number) m.get(k)).longValue();
  }

  static String field(Map<String, Object> m, String k, int limit, boolean required) {
    Object v = m.get(k);
    valid(v == null || v instanceof String, "字段格式有误");
    String s = str(m, k).strip();
    valid(
        (!required || !s.isBlank())
            && s.length() <= limit
            && s.chars().noneMatch(Character::isISOControl),
        "请检查必填内容与长度");
    return s;
  }

  static int num(Map<String, Object> m, String k, int min, int max) {
    Object v = m.get(k);
    valid(
        (v instanceof Integer || v instanceof Long) && amount(m, k) >= min && amount(m, k) <= max,
        "数值超出范围或不是整数");
    return n(m, k);
  }

  static String phone(Map<String, Object> m) {
    String p = str(m, "phone");
    valid(p.matches("1[0-9]{10}"), "请输入 11 位手机号");
    return p;
  }

  static String clock(Map<String, Object> m, String k) {
    String t = str(m, k);
    valid(t.matches("([01][0-9]|2[0-3]):[0-5][0-9]"), "请输入有效时刻");
    return t;
  }

  static LocalDate day(String s) {
    try {
      return LocalDate.parse(s);
    } catch (DateTimeException e) {
      throw new IllegalArgumentException();
    }
  }

  static LocalDate today() {
    return LocalDate.now(ZONE);
  }

  static List<LocalDate> nights(LocalDate a, LocalDate b) {
    valid(
        !a.isBefore(today())
            && b.isAfter(a)
            && !b.isAfter(a.plusDays(30))
            && !b.isAfter(today().plusDays(366)),
        "请在未来一年内选择 1 至 30 晚");
    return a.datesUntil(b).toList();
  }

  static int fee(int base, int plus, int discount) {
    return (int) (((long) base + plus) * discount + 50) / 100;
  }

  static long deposit(String mode, int fixed, long total) {
    return switch (mode) {
      case "免收" -> 0;
      case "固定" -> Math.min(fixed, total);
      case "全额" -> total;
      default -> throw new IllegalArgumentException();
    };
  }

  static String pass(Map<String, Object> m) {
    String p = str(m, "password");
    valid(
        p.strip().length() >= 10 && p.getBytes(StandardCharsets.UTF_8).length <= 72,
        "密码至少 10 位，最多 72 字节");
    return p;
  }

  Map<String, Object> find(String sql, Object... args) {
    var rows = db.queryForList(sql, args);
    return rows.isEmpty() ? Map.of() : rows.getFirst();
  }

  Map<String, Object> customer(HttpSession s, boolean required) {
    var v =
        find(
            "select " + MEMBER + " from member where id=? and generation=?",
            s.getAttribute("member"),
            s.getAttribute("gen"));
    if (required && v.isEmpty())
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录会员账号");
    return v;
  }

  static void normal(Map<String, Object> m) {
    conflict(m.isEmpty() || "正常".equals(m.get("state")), "会员受限，请联系前台");
  }

  @PostMapping("/access")
  Map<String, Object> access(@RequestBody Map<String, Object> m, HttpServletRequest req) {
    HttpSession s = req.getSession();
    if ("退出".equals(m.get("op"))) {
      s.removeAttribute("member");
      s.removeAttribute("gen");
      return Map.of("ok", true);
    }
    String p = phone(m), password = pass(m);
    if ("注册".equals(m.get("op"))) {
      db.update(
          "insert into member(title,phone,pwd) values(?,?,?)",
          field(m, "title", 32, true),
          p,
          accounts.encoder().encode(password));
    }
    var r = find("select id,pwd,generation from member where phone=?", p);
    if (!accounts.encoder().matches(password, (String) r.getOrDefault("pwd", accounts.dummy()))
        || r.isEmpty()) {
      accounts.audit("guest", "会员登录", "-", "拒绝");
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "手机号或密码有误");
    }
    req.changeSessionId();
    s.setAttribute("member", r.get("id"));
    s.setAttribute("gen", r.get("generation"));
    accounts.audit("会员" + r.get("id"), "会员登录", "-", "成功");
    return customer(s, true);
  }

  // 单店写入以同一个策略行作互斥锁，所有房晚、会员限额与账本的变更都在同一事务内。
  Map<String, Object> lock() {
    return db.queryForMap("select * from policy where id=1 for update");
  }

  Map<String, Object> policy() {
    return db.queryForMap("select * from policy where id=1");
  }

  void trace(String code, String actor, String action, String state, String note) {
    db.update(
        "insert into history(code,at_ms,actor,operation,state,note) values(?,?,?,?,?,?)",
        code,
        System.currentTimeMillis(),
        actor,
        action,
        state,
        note);
    accounts.audit(actor, action, code, state);
  }

  void money(String code, String actor, String action, String tender, long value, int credits) {
    db.update(
        "insert into ledger(code,biz_day,at_ms,actor,operation,tender,amount,credits) values(?,?,?,?,?,?,?,?)",
        code,
        today(),
        System.currentTimeMillis(),
        actor,
        action,
        tender,
        value,
        credits);
  }

  void expire() {
    long now = System.currentTimeMillis();
    for (String code :
        db.queryForList(
            "select code from booking where state='待定金' and expires<=?", String.class, now)) {
      db.update("update booking set state='已超时',rev=rev+1 where code=?", code);
      trace(code, "系统", "到期释放", "已超时", "");
    }
  }

  @Transactional
  @Scheduled(fixedDelay = 10000)
  public void reap() {
    lock();
    expire();
  }

  static String active() {
    return "(b.state in ('待审核','已确认','已入住') or (b.state='待定金' and b.expires>?))";
  }

  Map<String, Object> matrix(
      LocalDate a, LocalDate b, int discount, boolean staff, Map<String, Object> p) {
    var days = nights(a, b);
    var rooms =
        db.queryForList("select * from room " + (staff ? "" : "where active=1 ") + "order by id");
    var overrides = new HashMap<String, Map<String, Object>>();
    for (var d : db.queryForList("select * from special where stay>=? and stay<?", a, b))
      overrides.put(d.get("room_id") + ":" + d.get("stay"), d);
    var taken = new HashMap<String, Integer>();
    for (var d :
        db.queryForList(
            "select l.room_id,l.stay,sum(l.qty) used_qty from night l join booking b on b.code=l.code where l.stay>=? and l.stay<? and "
                + active()
                + " group by l.room_id,l.stay",
            a,
            b,
            System.currentTimeMillis()))
      taken.put(d.get("room_id") + ":" + d.get("stay"), n(d, "used_qty"));
    for (var r : rooms) {
      var rates = new ArrayList<Map<String, Object>>();
      for (LocalDate date : days) {
        String key = r.get("id") + ":" + date;
        var d = overrides.getOrDefault(key, Map.of());
        boolean weekend = date.getDayOfWeek().getValue() >= 6;
        int cap = d.get("capacity") == null ? n(r, "capacity") : n(d, "capacity");
        boolean special = d.get("fee") != null;
        int base = special ? n(d, "fee") : n(r, weekend ? "weekend_fee" : "weekday_fee");
        int used = taken.getOrDefault(key, 0);
        boolean closed =
            str(p, "closed").contains("" + date.getDayOfWeek().getValue()) || n(r, "active") == 0;
        var item = new HashMap<String, Object>(d);
        item.putAll(
            Map.of(
                "stay",
                date.toString(),
                "limit",
                cap,
                "used",
                used,
                "left",
                closed ? 0 : cap - used,
                "tier",
                special ? "指定日" : weekend ? "周末" : "平日",
                "base",
                base,
                "plain",
                fee(base, 0, discount),
                "meal",
                fee(base, n(r, "breakfast"), discount),
                "closed",
                closed));
        rates.add(item);
      }
      r.put("rates", rates);
      r.put(
          "likes",
          db.queryForObject(
              "select coalesce(sum(liked),0) from booking where room_id=?",
              Long.class,
              r.get("id")));
      r.put(
          "reviews",
          db.queryForList(
              "select comment_text from booking where room_id=? and comment_text<>'' order by id desc limit 5",
              r.get("id")));
    }
    return Map.of("rooms", rooms, "policy", p, "discount", discount);
  }

  @GetMapping("/home")
  Map<String, Object> home(HttpSession s) {
    var p = policy();
    return Map.of(
        "member",
        customer(s, false),
        "hotel",
        p.get("hotel"),
        "today",
        today().toString(),
        "online",
        p.get("online"));
  }

  @GetMapping("/rates")
  Map<String, Object> rates(
      HttpSession s,
      @RequestParam LocalDate arrive,
      @RequestParam LocalDate depart,
      @RequestParam(defaultValue = "false") boolean desk,
      @RequestParam(defaultValue = "") String phone,
      @RequestParam(defaultValue = "false") boolean calendar) {
    var p = policy();
    Map<String, Object> m = Map.of();
    if (desk) {
      accounts.require(s, calendar ? "calendar" : "orders");
      if (!phone.isEmpty()) m = find("select discount from member where phone=?", phone);
    } else {
      allowed(n(p, "online") == 1);
      m = customer(s, false);
    }
    return matrix(arrive, depart, m.isEmpty() ? 100 : n(m, "discount"), desk, p);
  }

  static String digest(String s) {
    try {
      return HexFormat.of()
          .formatHex(
              java.security.MessageDigest.getInstance("SHA-256")
                  .digest(s.getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  static void limit(Map<String, Object> p, int daily, int weekly) {
    conflict(daily < n(p, "day_max"), "已达每日预订上限");
    conflict(weekly < n(p, "week_max"), "已达本周预订上限");
  }

  @Transactional
  @PostMapping("/book")
  Map<String, Object> book(HttpSession s, @RequestBody Map<String, Object> input) {
    var p = lock();
    expire();
    boolean desk = Boolean.TRUE.equals(input.get("desk"));
    String ph = phone(input);
    var m = desk ? find("select " + MEMBER + " from member where phone=?", ph) : customer(s, true);
    String actor = desk ? accounts.require(s, "orders").login() : "会员" + m.get("id");
    allowed(desk || ph.equals(m.get("phone")));
    String requestId = str(input, "request_id");
    valid(requestId.matches("[a-zA-Z0-9-]{16,40}"), "缺少提交标识");
    String hash =
        digest(
            actor
                + "|"
                + new TreeMap<>(input)
                    .entrySet().stream()
                        .map(
                            x ->
                                x.getKey().length()
                                    + ":"
                                    + x.getKey()
                                    + ":"
                                    + String.valueOf(x.getValue()).length()
                                    + ":"
                                    + x.getValue())
                        .toList());
    var old = find("select code,fingerprint from booking where request_id=?", requestId);
    if (!old.isEmpty()) {
      conflict(hash.equals(old.get("fingerprint")), "提交标识已使用，请核对原单");
      return Map.of("code", old.get("code"));
    }
    normal(m);
    if (desk && !m.isEmpty()) valid(Boolean.TRUE.equals(input.get("verified")), "请核对会员归属");
    if (!desk) {
      allowed(n(p, "online") == 1);
      String t = LocalTime.now(ZONE).toString().substring(0, 5);
      conflict(
          str(p, "opening").compareTo(t) <= 0 && str(p, "closing").compareTo(t) >= 0, "当前不在在线预订时段");
      valid(Boolean.TRUE.equals(input.get("read")), "请确认预订须知");
    }
    conflict(Objects.equals(input.get("policy_rev"), p.get("rev")), "预订规则已变化，请重新查询");
    LocalDate a = day(str(input, "arrive")), b = day(str(input, "depart"));
    nights(a, b);
    int id = num(input, "room_id", 1, Integer.MAX_VALUE),
        qty = num(input, "qty", 1, 20),
        discount = m.isEmpty() ? 100 : n(m, "discount");
    String service = str(input, "service");
    valid(Set.of("含早", "不含早").contains(service), "请选择服务类型");
    var counts =
        db.queryForMap(
            "select count(*) weekly,count(case when placed=? then 1 end) daily from booking where phone=? and placed>=? and state not in ('已拒绝','已超时','已取消','待退款','已退款')",
            today(),
            ph,
            today().with(DayOfWeek.MONDAY));
    limit(p, n(counts, "daily"), n(counts, "weekly"));
    var r = quotedRoom(a, b, discount, p, id);
    int persons = num(input, "persons", qty, qty * n(r, "beds"));
    long total = 0;
    String code =
        "H"
            + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 16)
                .toUpperCase(Locale.ROOT);
    List<Map<String, Object>> lines = new ArrayList<>();
    for (Object item : (List<?>) r.get("rates")) {
      var d = cast(item);
      conflict(n(d, "left") >= qty, d.get("stay") + " 余房不足，请重新选房");
      int price = n(d, service.equals("含早") ? "meal" : "plain");
      total += (long) price * qty;
      lines.add(Map.of("stay", d.get("stay"), "fee", price, "tier", d.get("tier")));
    }
    long deposit = deposit(str(p, "mode_name"), n(p, "fixed_fee"), total);
    conflict(
        (input.get("total") instanceof Long || input.get("total") instanceof Integer)
            && amount(input, "total") == total
            && (input.get("deposit") instanceof Long || input.get("deposit") instanceof Integer)
            && amount(input, "deposit") == deposit,
        "房费或定金已变化，请重新查询");
    String title = field(input, "title", 32, true),
        memo = field(input, "memo", 200, false),
        arrival = clock(input, "arrival");
    String extra =
        str(p, "extra").isBlank() ? "" : str(p, "extra") + " · " + field(input, "extra", 80, false);
    long now = System.currentTimeMillis();
    String state = deposit > 0 ? "待定金" : "待审核";
    db.update(
        "insert into booking(code,request_id,fingerprint,channel,creator,member_id,phone,title,memo,extra,arrival,created,placed,arrive,depart,room_id,room_name,service,qty,persons,discount,total,deposit,expires,window_mins,state) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        code,
        requestId,
        hash,
        desk ? "前台" : "自助",
        actor,
        m.get("id"),
        ph,
        title,
        memo,
        extra,
        arrival,
        now,
        today(),
        a,
        b,
        id,
        r.get("title"),
        service,
        qty,
        persons,
        discount,
        total,
        deposit,
        deposit > 0 ? now + n(p, "ttl") * 60000L : 0,
        p.get("refund_minutes"),
        state);
    for (var d : lines)
      db.update(
          "insert into night values(?,?,?,?,?,?)",
          code,
          d.get("stay"),
          id,
          qty,
          d.get("fee"),
          d.get("tier"));
    trace(code, actor, desk ? "前台代订" : "在线预订", state, "");
    return Map.of("code", code);
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> cast(Object o) {
    return (Map<String, Object>) o;
  }

  Map<String, Object> quotedRoom(
      LocalDate a, LocalDate b, int discount, Map<String, Object> p, int id) {
    for (Object row : (List<?>) matrix(a, b, discount, false, p).get("rooms")) {
      if (n(cast(row), "id") == id) return cast(row);
    }
    throw new ResponseStatusException(HttpStatus.CONFLICT, "房型不可订");
  }

  @Transactional
  @PostMapping("/action")
  Map<String, Object> action(HttpSession s, @RequestBody Map<String, Object> input) {
    lock();
    expire();
    String code = str(input, "code"),
        op = str(input, "op"),
        note = field(input, "note", 200, false);
    boolean desk = Boolean.TRUE.equals(input.get("desk"));
    var m = desk ? Map.<String, Object>of() : customer(s, true);
    String actor = desk ? accounts.require(s, "orders").login() : "会员" + m.get("id");
    var r = find("select * from booking where code=?", code);
    allowed(!r.isEmpty() && (desk || Objects.equals(m.get("id"), r.get("member_id"))));
    conflict(Objects.equals(input.get("rev"), r.get("rev")), "订单已变化，请刷新");
    String state = str(r, "state"), next = state, tender = str(r, "tender");
    long paid = amount(r, "paid"), deposit = amount(r, "deposit"), now = System.currentTimeMillis();
    int credits = n(r, "credits");
    boolean pending = state.equals("待审核"),
        confirmed = state.equals("已确认"),
        unpaid = state.equals("待定金");
    boolean cancellable = pending || confirmed || unpaid;
    if (!desk) allowed(Set.of("取消", "储值支付", "点评").contains(op));
    if (Set.of("登记定金", "确认退款", "办理离店").contains(op)) accounts.require(s, "settle");
    switch (op) {
      case "修改资料" -> {
        conflict(cancellable, "当前状态不可修改");
        db.update(
            "update booking set title=?,arrival=?,memo=? where code=?",
            field(input, "title", 32, true),
            clock(input, "arrival"),
            field(input, "memo", 200, false),
            code);
      }
      case "登记定金", "储值支付" -> {
        conflict(unpaid && amount(r, "expires") > now, "非待定金订单或已超时");
        if (op.equals("储值支付")) {
          allowed(!desk);
          normal(m);
          credits = num(input, "credits", 0, (int) Math.min(deposit, Integer.MAX_VALUE));
          conflict(
              db.update(
                      "update member set balance=balance-?,points=points-?,rev=rev+1 where id=? and balance>=? and points>=?",
                      deposit - credits,
                      credits,
                      m.get("id"),
                      deposit - credits,
                      credits)
                  == 1,
              "储值余额或积分不足");
          tender = "储值";
        } else {
          valid(!note.isBlank(), "请输入线下收款凭据");
          tender = "线下";
        }
        paid = now;
        money(code, actor, "收定金", tender, deposit, credits);
        next = "待审核";
      }
      case "审核通过" -> {
        conflict(pending, "非待审核订单");
        next = "已确认";
      }
      case "拒绝", "取消", "爽约" -> {
        conflict(
            op.equals("拒绝")
                ? pending
                : op.equals("爽约")
                    ? confirmed && !today().isBefore(day(str(r, "arrive")))
                    : cancellable,
            "当前状态不可办理");
        valid(!note.isBlank(), "请注明原因");
        if (!desk && paid > 0)
          conflict(now <= paid + 60000L * n(r, "window_mins"), "已过自助退款期限，请联系前台");
        next = op.equals("拒绝") ? "已拒绝" : op.equals("爽约") ? "已爽约" : "已取消";
        if (paid > 0) {
          if (tender.equals("储值")) {
            db.update(
                "update member set balance=balance+?,points=points+?,rev=rev+1 where id=?",
                deposit - credits,
                credits,
                r.get("member_id"));
            money(code, actor, "退定金", tender, -deposit, -credits);
            next = "已退款";
          } else next = "待退款";
        }
      }
      case "确认退款" -> {
        conflict(state.equals("待退款"), "非待退款订单");
        valid(!note.isBlank(), "请输入线下退款凭据");
        money(code, actor, "退定金", tender, -deposit, 0);
        next = "已退款";
      }
      case "办理入住" -> {
        conflict(
            confirmed
                && !today().isBefore(day(str(r, "arrive")))
                && today().isBefore(day(str(r, "depart"))),
            "仅入住期间的已确认订单可入住");
        valid(!note.isBlank(), "请填写房号");
        next = "已入住";
      }
      case "办理离店" -> {
        conflict(state.equals("已入住"), "尚未办理入住");
        valid(!note.isBlank(), "请填写结账凭据");
        long rest = amount(r, "total") - deposit;
        if (rest > 0) money(code, actor, "结尾款", "线下", rest, 0);
        next = "已离店";
      }
      case "点评" -> {
        allowed(!desk);
        normal(m);
        conflict(state.equals("已离店") && str(r, "comment_text").isEmpty(), "离店后可点评一次");
        valid(!note.isBlank(), "请输入点评");
        db.update(
            "update booking set comment_text=?,liked=? where code=?",
            note,
            Boolean.TRUE.equals(input.get("liked")) ? 1 : 0,
            code);
        note = "";
      }
      case "删除点评" -> {
        accounts.require(s, "rooms");
        conflict(!str(r, "comment_text").isEmpty(), "无点评");
        db.update("update booking set comment_text='',liked=0 where code=?", code);
      }
      default -> throw new IllegalArgumentException();
    }
    db.update(
        "update booking set state=?,paid=?,tender=?,credits=?,rev=rev+1 where code=?",
        next,
        paid,
        tender,
        credits,
        code);
    trace(code, actor, op, next, note);
    return Map.of("state", next);
  }

  @Transactional
  @PostMapping("/save")
  Map<String, Object> save(HttpSession s, @RequestBody Map<String, Object> m) {
    String kind = str(m, "kind");
    String actor =
        accounts
            .require(s, Set.of("members", "credit").contains(kind) ? "members" : "rooms")
            .login();
    lock();
    expire();
    int rev = num(m, "rev", 0, Integer.MAX_VALUE), id = num(m, "id", 0, Integer.MAX_VALUE);
    int updated = 0;
    String subject = String.valueOf(id);
    switch (kind) {
      case "rooms" -> {
        String title = field(m, "title", 40, true), intro = field(m, "intro", 200, true);
        int cap = num(m, "capacity", 0, 999),
            beds = num(m, "beds", 1, 12),
            weekday = num(m, "weekday_fee", 1, 10000000),
            weekend = num(m, "weekend_fee", 1, 10000000),
            breakfast = num(m, "breakfast", 0, 1000000),
            art = num(m, "art", 1, 3),
            enabled = num(m, "active", 0, 1);
        if (id == 0) {
          updated =
              db.update(
                  "insert into room(title,intro,beds,capacity,weekday_fee,weekend_fee,breakfast,art,active) values(?,?,?,?,?,?,?,?,?)",
                  title,
                  intro,
                  beds,
                  cap,
                  weekday,
                  weekend,
                  breakfast,
                  art,
                  enabled);
          subject = title;
        } else {
          conflict(
              db.queryForList(
                      "select l.stay from night l join booking b on b.code=l.code left join special d on d.room_id=l.room_id and d.stay=l.stay where l.room_id=? and l.stay>=? and d.capacity is null and "
                          + active()
                          + " group by l.stay having sum(l.qty)>?",
                      id,
                      today(),
                      System.currentTimeMillis(),
                      cap)
                  .isEmpty(),
              "房量低于已有预订");
          updated =
              db.update(
                  "update room set title=?,intro=?,beds=?,capacity=?,weekday_fee=?,weekend_fee=?,breakfast=?,art=?,active=?,rev=rev+1 where id=? and rev=?",
                  title,
                  intro,
                  beds,
                  cap,
                  weekday,
                  weekend,
                  breakfast,
                  art,
                  enabled,
                  id,
                  rev);
        }
      }
      case "special" -> {
        LocalDate date = day(str(m, "stay"));
        nights(date, date.plusDays(1));
        subject = id + " / " + date;
        Integer cap = m.get("capacity") == null ? null : num(m, "capacity", 0, 999),
            fee = m.get("fee") == null ? null : num(m, "fee", 1, 10000000);
        var baseRoom = find("select capacity from room where id=?", id);
        valid(!baseRoom.isEmpty(), "房型不存在");
        int fallback = n(baseRoom, "capacity");
        long used =
            db.queryForObject(
                "select coalesce(sum(l.qty),0) from night l join booking b on b.code=l.code where l.room_id=? and l.stay=? and "
                    + active(),
                Long.class,
                id,
                date,
                System.currentTimeMillis());
        conflict(used <= (cap == null ? fallback : cap), "房量不能小于已订数量");
        updated =
            rev == 0
                ? db.update(
                    "insert into special(room_id,stay,capacity,fee) values(?,?,?,?)",
                    id,
                    date,
                    cap,
                    fee)
                : db.update(
                    "update special set capacity=?,fee=?,rev=rev+1 where room_id=? and stay=? and rev=?",
                    cap,
                    fee,
                    id,
                    date,
                    rev);
      }
      case "policy" -> {
        String mode = str(m, "mode_name"),
            closed = str(m, "closed"),
            opening = clock(m, "opening"),
            closing = clock(m, "closing");
        valid(
            Set.of("免收", "固定", "全额").contains(mode)
                && closed.matches("[1-7]{0,7}")
                && opening.compareTo(closing) <= 0,
            "请核对营业时段、休息日和定金方式");
        updated =
            db.update(
                "update policy set hotel=?,notice=?,online=?,opening=?,closing=?,closed=?,extra=?,mode_name=?,fixed_fee=?,ttl=?,refund_minutes=?,day_max=?,week_max=?,rev=rev+1 where id=1 and rev=?",
                field(m, "hotel", 48, true),
                field(m, "notice", 300, true),
                num(m, "online", 0, 1),
                opening,
                closing,
                closed,
                field(m, "extra", 24, false),
                mode,
                num(m, "fixed_fee", 1, 10000000),
                num(m, "ttl", 1, 1440),
                num(m, "refund_minutes", 0, 525600),
                num(m, "day_max", 1, 200),
                num(m, "week_max", 1, 1000),
                rev);
      }
      case "members" -> {
        String name = field(m, "title", 32, true), state = str(m, "state");
        int discount = num(m, "discount", 1, 100);
        valid(Set.of("正常", "黑名单", "冻结").contains(state), "会员状态有误");
        if (id == 0) {
          updated =
              db.update(
                  "insert into member(title,phone,pwd,state,discount) values(?,?,?,?,?)",
                  name,
                  phone(m),
                  accounts.encoder().encode(pass(m)),
                  state,
                  discount);
          subject = name;
        } else
          updated =
              db.update(
                  "update member set title=?,state=?,discount=?,pwd=coalesce(?,pwd),generation=generation+1,rev=rev+1 where id=? and rev=?",
                  name,
                  state,
                  discount,
                  str(m, "password").isBlank() ? null : accounts.encoder().encode(pass(m)),
                  id,
                  rev);
      }
      case "credit" -> {
        accounts.require(s, "settle");
        int cash = num(m, "cash", 0, 10000000), pts = num(m, "points", 0, 10000000);
        valid(cash + pts > 0, "金额和积分不可同时为零");
        subject = "会员" + id + " / " + field(m, "note", 64, true);
        updated =
            db.update(
                "update member set balance=balance+?,points=points+?,rev=rev+1 where id=? and rev=? and state='正常'",
                cash,
                pts,
                id,
                rev);
        money("M" + id, actor, "储值入账", "线下", cash, pts);
      }
      default -> throw new IllegalArgumentException();
    }
    conflict(updated == 1, "记录受限或已更新，请刷新");
    accounts.audit(actor, "save." + kind, subject, "成功");
    return Map.of("ok", true);
  }

  @GetMapping("/list")
  Map<String, Object> list(
      HttpSession s,
      @RequestParam String kind,
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "") String status,
      @RequestParam(defaultValue = "") String date,
      @RequestParam(defaultValue = "1") int page) {
    boolean mine = kind.equals("mine");
    if (!mine) accounts.require(s, kind);
    valid(page >= 1 && keyword.length() <= 100, "查询范围有误");
    String select = "*", from, columns;
    List<Object> args = new ArrayList<>();
    Map<String, Object> result = new HashMap<>();
    switch (kind) {
      case "mine", "orders" -> {
        from = "booking where 1=1";
        columns = "title,phone,code,creator,room_name";
        select =
            "id,code,title,phone,channel,room_name,cast(arrive as char) arrive,cast(depart as char) depart,arrival,persons,qty,service,total,deposit,state,rev,created,paid,expires,tender,creator";
        if (mine) {
          from += " and member_id=?";
          args.add(customer(s, true).get("id"));
        }
        if (!date.isBlank()) {
          from += " and arrive=?";
          args.add(day(date));
        }
      }
      case "members" -> {
        select =
            MEMBER
                + ",(select count(*) from history h join booking b on b.code=h.code where b.member_id=member.id and h.operation='爽约') missed";
        from = "member where 1=1";
        columns = "title,phone";
      }
      case "rooms" -> {
        from = "room where 1=1";
        columns = "title,intro";
        result.put("policy", policy());
      }
      case "ledger" -> {
        from = "ledger where biz_day=?";
        columns = "actor,operation,code,tender";
        LocalDate d = date.isBlank() ? today() : day(date);
        args.add(d);
        result.put(
            "summary",
            find(
                "select coalesce(sum(if(operation='收定金',amount,0)),0) collected,coalesce(sum(if(operation='退定金',-amount,0)),0) refunded,coalesce(sum(if(operation='结尾款',amount,0)),0) settled from ledger where biz_day=?",
                d));
        result.put(
            "clerks",
            db.queryForList(
                "select creator,count(*) orders_count,sum(qty) rooms_count from booking where placed=? and channel='前台' group by creator",
                d));
      }
      default -> throw new IllegalArgumentException();
    }
    if (!keyword.isBlank()) {
      from += " and locate(?,concat_ws(' '," + columns + "))>0";
      args.add(keyword.strip());
    }
    if (!status.isBlank()) {
      valid(Set.of("mine", "orders", "members").contains(kind), "筛选无效");
      from += " and state=?";
      args.add(status);
    }
    long total = db.queryForObject("select count(*) from " + from, Long.class, args.toArray());
    long current = Math.min(page, Math.max(1, (total + 9) / 10));
    args.add((current - 1) * 10);
    result.put(
        "rows",
        db.queryForList(
            "select " + select + " from " + from + " order by id desc limit 10 offset ?",
            args.toArray()));
    result.put("total", total);
    result.put("page", current);
    return result;
  }

  @GetMapping("/detail")
  Map<String, Object> detail(
      HttpSession s,
      @RequestParam String code,
      @RequestParam(defaultValue = "false") boolean desk) {
    if (desk) accounts.require(s, "orders");
    var r = find("select * from booking where code=?", code);
    allowed(
        !r.isEmpty() && (desk || Objects.equals(customer(s, true).get("id"), r.get("member_id"))));
    for (String key : List.of("arrive", "depart", "placed")) r.put(key, str(r, key));
    r.remove("fingerprint");
    r.remove("request_id");
    r.put(
        "lines",
        db.queryForList(
            "select cast(stay as char) stay,qty,fee,tier from night where code=? order by stay",
            code));
    r.put(
        "events",
        db.queryForList(
            "select at_ms,operation,state"
                + (desk ? ",actor,note" : "")
                + " from history where code=? order by id desc",
            code));
    return r;
  }
}
