package io.github.jdholmes48.datadict.core.javadoc;

import static java.lang.String.format;

import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turns a raw Javadoc comment into the plain-text description stored in the dictionary.
 *
 * <p>Called by the annotation processor's {@code DialectContext.javadoc()} and by the testkit's
 * context, so contract tests and real builds produce the same descriptions. The rules:
 *
 * <ul>
 *   <li>Everything from the first block tag, such as {@code @since} or {@code @see}, is dropped.
 *   <li>{@code {@code x}}, {@code {@literal x}} and other inline tags become their text; {@code
 *       {@link Type#member label}} becomes the label, or {@code Type.member} without one; {@code
 *       {@inheritDoc}} and {@code {@docRoot}} are dropped.
 *   <li>HTML tags are removed and HTML entities such as {@code &lt;} are decoded. Text inside
 *       inline tags is kept as written.
 *   <li>Whitespace collapses to single spaces. Paragraphs, separated by a blank line or a {@code
 *       <p>} tag, stay separated by one blank line.
 * </ul>
 *
 * <p>The result is plain text, not HTML: adapters must still escape it before rendering.
 */
public final class Javadoc {

  private static final Pattern BLOCK_TAG = Pattern.compile("(?m)^[ \\t]*@\\w");
  private static final Pattern PARAGRAPH_TAG = Pattern.compile("(?i)</?p\\b[^>]*>");
  private static final Pattern SPACING_TAG =
      Pattern.compile(
          "(?i)</?(br|li|ul|ol|dl|dt|dd|tr|td|th|table|div|pre|blockquote|h[1-6])\\b[^>]*>");
  private static final Pattern HTML_TAG = Pattern.compile("<[^>]*>");
  private static final Pattern ENTITY =
      Pattern.compile("&(#\\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]+);");
  private static final Map<String, String> ENTITIES =
      Map.of("lt", "<", "gt", ">", "amp", "&", "quot", "\"", "apos", "'", "nbsp", " ");
  private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n[ \\t]*\\n");
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");

  private Javadoc() {}

  /**
   * Converts a doc comment, as {@code Elements.getDocComment} returns it, to a description.
   *
   * @param docComment the raw comment, or {@code null} when the element has none
   * @return the description, or an empty string; never {@code null}
   */
  public static String toDescription(String docComment) {
    if (docComment == null) {
      return "";
    }
    Matcher blockTag = BLOCK_TAG.matcher(docComment);
    String body = blockTag.find() ? docComment.substring(0, blockTag.start()) : docComment;

    StringBuilder text = new StringBuilder();
    int at = 0;
    while (at < body.length()) {
      int open = body.indexOf("{@", at);
      int close = open < 0 ? -1 : closingBrace(body, open);
      if (close < 0) {
        text.append(html(body.substring(at)));
        break;
      }
      text.append(html(body.substring(at, open)));
      text.append(inlineTag(body.substring(open + 2, close)));
      at = close + 1;
    }

    return Arrays.stream(PARAGRAPH_BREAK.split(text))
        .map(paragraph -> WHITESPACE.matcher(paragraph).replaceAll(" ").strip())
        .filter(paragraph -> !paragraph.isEmpty())
        .collect(Collectors.joining("\n\n"));
  }

  /** The index of the brace that closes the one at {@code open}, or -1 if it is never closed. */
  private static int closingBrace(String text, int open) {
    int depth = 0;
    for (int i = open; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '{') {
        depth++;
      } else if (c == '}' && --depth == 0) {
        return i;
      }
    }
    return -1;
  }

  /** The text of an inline tag, given what follows its opening {@code {@}. */
  private static String inlineTag(String tag) {
    String[] parts = tag.split("\\s+", 2);
    String rest = parts.length > 1 ? parts[1].strip() : "";
    return switch (parts[0]) {
      case "link", "linkplain", "value" -> link(rest);
      case "inheritDoc", "docRoot" -> "";
      default -> rest;
    };
  }

  /** The label of a link, or its reference written as {@code Type.member}. */
  private static String link(String target) {
    int depth = 0;
    int end = target.length();
    for (int i = 0; i < target.length(); i++) {
      char c = target.charAt(i);
      if (c == '(') {
        depth++;
      } else if (c == ')') {
        depth--;
      } else if (Character.isWhitespace(c) && depth == 0) {
        end = i;
        break;
      }
    }
    String label = target.substring(end).strip();
    if (!label.isEmpty()) {
      return label;
    }
    String reference = target.substring(0, end);
    return (reference.startsWith("#") ? reference.substring(1) : reference).replace('#', '.');
  }

  /** Text outside inline tags: paragraph tags become breaks, other tags go, entities decode. */
  private static String html(String text) {
    String withBreaks = PARAGRAPH_TAG.matcher(text).replaceAll("\n\n");
    String spaced = SPACING_TAG.matcher(withBreaks).replaceAll(" ");
    String plain = HTML_TAG.matcher(spaced).replaceAll("");
    return ENTITY
        .matcher(plain)
        .replaceAll(match -> Matcher.quoteReplacement(entity(match.group(1))));
  }

  private static String entity(String name) {
    if (name.startsWith("#")) {
      boolean hex = name.length() > 1 && (name.charAt(1) == 'x' || name.charAt(1) == 'X');
      int codePoint = Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10);
      return Character.isValidCodePoint(codePoint)
          ? Character.toString(codePoint)
          : format("&%s;", name);
    }
    return ENTITIES.getOrDefault(name, format("&%s;", name));
  }
}
