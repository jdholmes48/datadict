package io.github.jdholmes48.datadict.core.lint;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks {@code @DataField(example)} values for data that looks real, so it does not ship in a JAR
 * or show in the UI.
 *
 * <p>Called by the annotation processor for every example. The checks are heuristics: they catch
 * common mistakes, not every possible real value.
 */
public final class ExampleLinter {

  private static final Pattern EMAIL =
      Pattern.compile("[A-Za-z0-9._%+-]+@((?:[A-Za-z0-9-]+\\.)*[A-Za-z0-9-]+)");
  private static final Set<String> RESERVED_DOMAINS =
      Set.of("example.com", "example.org", "example.net");
  private static final Set<String> RESERVED_TLDS =
      Set.of("test", "example", "invalid", "localhost");

  private static final List<Pattern> PHONES =
      List.of(
          // International, such as +44 20 7946 0958.
          Pattern.compile("(?<![\\w+])\\+\\d[\\d ().-]{6,}\\d(?![\\w])"),
          // North American, such as (202) 555-0143 or 202.555.0143.
          Pattern.compile("(?<![\\w])\\(?\\d{3}\\)?[ .-]\\d{3}[ .-]\\d{4}(?![\\w])"),
          // National with a trunk prefix, such as 020 7946 0958.
          Pattern.compile("(?<![\\w])0\\d{2,4}[ -]?\\d{3,4}[ -]?\\d{3,4}(?![\\w])"));

  private static final Pattern SSN =
      Pattern.compile("(?<![\\w-])(\\d{3})[- ](\\d{2})[- ](\\d{4})(?![\\w-])");

  private static final Pattern CARD =
      Pattern.compile("(?<![\\d-])\\d(?:[ -]?\\d){12,18}(?![\\d-])");

  private ExampleLinter() {}

  /**
   * The rules an example breaks.
   *
   * @param example the value from {@code @DataField(example)}
   * @return the rules it breaks, in declaration order; empty when it looks fake
   */
  public static Set<ExampleRule> check(String example) {
    Set<ExampleRule> rules = EnumSet.noneOf(ExampleRule.class);
    if (example == null || example.isBlank()) {
      return rules;
    }
    if (hasRealEmail(example)) {
      rules.add(ExampleRule.EMAIL);
    }
    if (hasRealPhone(example)) {
      rules.add(ExampleRule.PHONE);
    }
    if (hasIssuableSsn(example)) {
      rules.add(ExampleRule.SSN);
    }
    if (hasCardNumber(example)) {
      rules.add(ExampleRule.CARD_NUMBER);
    }
    return rules;
  }

  private static boolean hasRealEmail(String text) {
    Matcher m = EMAIL.matcher(text);
    while (m.find()) {
      String domain = m.group(1).toLowerCase(Locale.ROOT);
      int dot = domain.lastIndexOf('.');
      String tld = domain.substring(dot + 1);
      boolean reserved =
          RESERVED_TLDS.contains(tld)
              || RESERVED_DOMAINS.stream()
                  .anyMatch(r -> domain.equals(r) || domain.endsWith("." + r));
      // An address needs a dot in its domain, except the reserved single-label names.
      if (!reserved && dot >= 0) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasRealPhone(String text) {
    for (Pattern phone : PHONES) {
      Matcher m = phone.matcher(text);
      while (m.find()) {
        String digits = digits(m.group());
        if (digits.length() >= 10
            && digits.length() <= 15
            && !sameDigitThroughout(digits)
            && !isFictional(digits)) {
          return true;
        }
      }
    }
    return false;
  }

  /** North American numbers in 555-0100 to 555-0199, with or without the country code 1. */
  private static boolean isFictional(String digits) {
    String national =
        digits.length() == 11 && digits.startsWith("1") ? digits.substring(1) : digits;
    return national.length() == 10 && national.startsWith("555", 3) && national.startsWith("01", 6);
  }

  private static boolean hasIssuableSsn(String text) {
    Matcher m = SSN.matcher(text);
    while (m.find()) {
      String area = m.group(1);
      boolean neverIssued =
          area.equals("000")
              || area.equals("666")
              || area.startsWith("9")
              || m.group(2).equals("00")
              || m.group(3).equals("0000");
      if (!neverIssued) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasCardNumber(String text) {
    Matcher m = CARD.matcher(text);
    while (m.find()) {
      String digits = digits(m.group());
      if (!sameDigitThroughout(digits) && passesLuhn(digits)) {
        return true;
      }
    }
    return false;
  }

  private static boolean sameDigitThroughout(String digits) {
    return digits.chars().allMatch(c -> c == digits.charAt(0));
  }

  static boolean passesLuhn(String digits) {
    int sum = 0;
    boolean doubled = false;
    for (int i = digits.length() - 1; i >= 0; i--) {
      int digit = digits.charAt(i) - '0';
      if (doubled) {
        digit *= 2;
        if (digit > 9) {
          digit -= 9;
        }
      }
      sum += digit;
      doubled = !doubled;
    }
    return sum % 10 == 0;
  }

  private static String digits(String text) {
    return text.replaceAll("\\D", "");
  }
}
