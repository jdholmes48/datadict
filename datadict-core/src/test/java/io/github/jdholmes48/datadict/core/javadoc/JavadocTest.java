package io.github.jdholmes48.datadict.core.javadoc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JavadocTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   \n  ", " @since 1.0\n", "{@inheritDoc}"})
  void hasNoDescription(String comment) {
    assertThat(Javadoc.toDescription(comment)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          ' The customer''s\\n  email address.\\n'          | 'The customer''s email address.'
          ' The SKU.\\n @since 1.2\\n @see Product\\n'      | The SKU.
          ' Write to info@example.com.'                    | Write to info@example.com.
          ' Use {@code List<String>}.'                     | Use List<String>.
          ' Like {@code {a: 1}} here.'                     | Like {a: 1} here.
          ' Kept {@literal <b>} and {@code &lt;}.'         | Kept <b> and &lt;.
          ' See {@link Order}.'                            | See Order.
          ' See {@link Order#total()}.'                    | See Order.total().
          ' See {@link #total}.'                           | See total.
          ' See {@link Order#find(String, int) finder}.'   | See finder.
          ' See {@linkplain Order the order}.'             | See the order.
          ' Max {@value Limits#MAX}.'                      | Max Limits.MAX.
          ' A {@unknownTag text} tag.'                     | A text tag.
          ' An {@code unclosed tag.'                       | An {@code unclosed tag.
          ' <b>Bold</b>, <i>italic</i>.'                   | Bold, italic.
          ' One<br>two<ul><li>three</li></ul>'             | One two three
          ' 5 &lt; 6 &amp;&amp; 7 &gt; 6, &quot;q&quot;'   | 5 < 6 && 7 > 6, "q"
          ' &#65;&#x42;&apos;&nbsp;x &unknown; &#x110000;' | 'AB'' x &unknown; &#x110000;'
          ' &amp;lt; stays escaped once.'                  | &lt; stays escaped once.
          ' Costs $1 \\\\ more.'                           | Costs $1 \\ more.
          """)
  void convertsToPlainText(String comment, String description) {
    assertThat(Javadoc.toDescription(unescape(comment))).isEqualTo(unescape(description));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        " First paragraph,\n still first.\n\n Second.\n",
        " First paragraph,\n still first.\n <p>\n Second.",
        " First paragraph, still first.<p>Second.</p>",
        " First paragraph, still first.\n \t \n\n<P class=\"x\">Second."
      })
  void keepsParagraphs(String comment) {
    assertThat(Javadoc.toDescription(comment))
        .isEqualTo("First paragraph, still first.\n\nSecond.");
  }

  private static String unescape(String text) {
    return text.replace("\\n", "\n").replace("\\\\", "\\");
  }
}
