package cn.zhuatech.hoteldesk;

import static cn.zhuatech.hoteldesk.Reservations.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class RulesTest {
  @Test
  void boundary() {
    assertEquals(
        java.util.List.of(today(), today().plusDays(1)), nights(today(), today().plusDays(2)));
  }

  @Test
  void zero() {
    assertThrows(ResponseStatusException.class, () -> nights(today(), today()));
  }

  @Test
  void longStay() {
    assertThrows(ResponseStatusException.class, () -> nights(today(), today().plusDays(31)));
  }

  @Test
  void halfUp() {
    assertEquals(901, fee(1000, 1, 90));
    assertEquals(51, fee(101, 0, 50));
  }

  @Test
  void full() {
    assertEquals(6000000000L, deposit("全额", 0, 6000000000L));
  }

  @Test
  void fixed() {
    assertEquals(100, deposit("固定", 200, 100));
  }

  @Test
  void free() {
    assertEquals(0, deposit("免收", 200, 100));
  }

  @Test
  void daily() {
    assertThrows(
        ResponseStatusException.class, () -> limit(Map.of("day_max", 1, "week_max", 10), 1, 1));
  }

  @Test
  void weekly() {
    assertThrows(
        ResponseStatusException.class, () -> limit(Map.of("day_max", 5, "week_max", 5), 1, 5));
  }

  @Test
  void integerOnly() {
    assertThrows(ResponseStatusException.class, () -> num(Map.of("q", 1.2), "q", 1, 2));
  }
}
