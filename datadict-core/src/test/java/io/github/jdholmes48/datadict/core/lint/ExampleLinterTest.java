package io.github.jdholmes48.datadict.core.lint;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Positive cases only look real: they use public test numbers, numbers reserved for drama, or
 * made-up domains, so this file holds no one's data.
 */
class ExampleLinterTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        " ",
        "ORD-2026-000123",
        "2026-12-22",
        "2026-12-22T10:30:00Z",
        "20261222103000",
        "42",
        "19.99",
        "SKU 1234-5678",
        "a@b",
        "@handle"
      })
  void acceptsValuesThatAreNotPersonalData(String example) {
    assertThat(ExampleLinter.check(example)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "someone@shop-sample.io",
        "First.Last+tag@mail.made-up-domain.dev",
        "Contact: sales@sample-shop.co.uk.",
        "someone@example.co"
      })
  void rejectsRealLookingEmails(String example) {
    assertThat(ExampleLinter.check(example)).containsExactly(ExampleRule.EMAIL);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "someone@example.com",
        "someone@EXAMPLE.ORG",
        "someone@example.net",
        "billing@mail.example.com",
        "someone@shop.test",
        "someone@shop.example",
        "someone@nowhere.invalid",
        "admin@localhost"
      })
  void acceptsReservedEmailDomains(String example) {
    assertThat(ExampleLinter.check(example)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "+44 20 7946 0958",
        "+442079460958",
        "(212) 555-1234",
        "212-555-1234",
        "212.555.1234",
        "020 7946 0958",
        "Call +1 212 555 1234 today"
      })
  void rejectsRealLookingPhoneNumbers(String example) {
    assertThat(ExampleLinter.check(example)).containsExactly(ExampleRule.PHONE);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "202-555-0143",
        "(202) 555-0100",
        "202.555.0199",
        "+1 202 555 0143",
        "+1 (202) 555-0123",
        "555-0143",
        "+1 23",
        "000 0000 0000"
      })
  void acceptsFictionalPhoneNumbers(String example) {
    assertThat(ExampleLinter.check(example)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"123-45-6789", "123 45 6789", "SSN: 078-05-1120."})
  void rejectsIssuableSocialSecurityNumbers(String example) {
    assertThat(ExampleLinter.check(example)).containsExactly(ExampleRule.SSN);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"000-12-3456", "666-12-3456", "912-34-5678", "123-00-4567", "123-45-0000"})
  void acceptsSocialSecurityNumbersThatAreNeverIssued(String example) {
    assertThat(ExampleLinter.check(example)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "4111 1111 1111 1111",
        "4111-1111-1111-1111",
        "4111111111111111",
        "5555 5555 5555 4444",
        "3782 822463 10005",
        "Card 4012888888881881 on file"
      })
  void rejectsCardNumbersThatPassTheLuhnCheck(String example) {
    assertThat(ExampleLinter.check(example)).containsExactly(ExampleRule.CARD_NUMBER);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"4111 1111 1111 1112", "0000 0000 0000 0000", "4444444444444444", "4111 1111"})
  void acceptsCardNumbersThatFailTheLuhnCheck(String example) {
    assertThat(ExampleLinter.check(example)).isEmpty();
  }

  @Test
  void reportsEveryRuleAValueBreaks() {
    assertThat(ExampleLinter.check("someone@shop-sample.io, 4111 1111 1111 1111"))
        .containsExactly(ExampleRule.EMAIL, ExampleRule.CARD_NUMBER);
  }

  @Test
  void describesRulesWithoutTheValue() {
    for (ExampleRule rule : ExampleRule.values()) {
      assertThat(rule.description()).isNotBlank();
      assertThat(rule.advice()).isNotBlank();
    }
  }

  @Test
  void computesTheLuhnCheck() {
    assertThat(ExampleLinter.passesLuhn("79927398713")).isTrue();
    assertThat(ExampleLinter.passesLuhn("79927398710")).isFalse();
  }
}
