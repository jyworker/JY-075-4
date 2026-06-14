/*
 * Copyright 2019 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.emv.qrcode.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import com.emv.qrcode.core.CRC;
import com.emv.qrcode.core.model.mpm.TagLengthString;
import com.emv.qrcode.decoder.mpm.DecoderMpm;
import com.emv.qrcode.model.mpm.MerchantPresentedMode;
import com.emv.qrcode.model.mpm.constants.MerchantPresentedModeCodes;

import br.com.fluentvalidator.context.Error;
import br.com.fluentvalidator.context.ValidationResult;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Service class for validating EMV QR Code MPM (Merchant Presented Mode) strings.
 * This service performs sequential validation of MPM QR code data and collects all
 * validation errors into a single ValidationResult.
 *
 * <p>Validation is performed in the following order:</p>
 * <ol>
 *   <li>Payload Format Indicator validation (must be "01")</li>
 *   <li>CRC-16 checksum validation</li>
 *   <li>Required fields validation (merchant name, country code, etc.)</li>
 * </ol>
 *
 * <p>All validation errors are collected and returned together, rather than stopping
 * at the first error.</p>
 *
 * @see MerchantPresentedMode
 * @see ValidationResult
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class EmvQrCodeValidationService {

  private static final String FIELD_PAYLOAD_FORMAT_INDICATOR = "PayloadFormatIndicator";
  private static final String FIELD_CRC = "CRC";
  private static final String FIELD_MERCHANT_NAME = "MerchantName";
  private static final String FIELD_COUNTRY_CODE = "CountryCode";
  private static final String FIELD_MERCHANT_CATEGORY_CODE = "MerchantCategoryCode";
  private static final String FIELD_TRANSACTION_CURRENCY = "TransactionCurrency";
  private static final String FIELD_MERCHANT_CITY = "MerchantCity";
  private static final String FIELD_MERCHANT_ACCOUNT_INFORMATION = "MerchantAccountInformation";
  private static final String FIELD_DECODE = "Decode";

  private static final String CODE_PAYLOAD_FORMAT_INDICATOR = MerchantPresentedModeCodes.ID_PAYLOAD_FORMAT_INDICATOR;
  private static final String CODE_CRC = MerchantPresentedModeCodes.ID_CRC;
  private static final String CODE_MERCHANT_NAME = MerchantPresentedModeCodes.ID_MERCHANT_NAME;
  private static final String CODE_COUNTRY_CODE = MerchantPresentedModeCodes.ID_COUNTRY_CODE;
  private static final String CODE_MERCHANT_CATEGORY_CODE = MerchantPresentedModeCodes.ID_MERCHANT_CATEGORY_CODE;
  private static final String CODE_TRANSACTION_CURRENCY = MerchantPresentedModeCodes.ID_TRANSACTION_CURRENCY;
  private static final String CODE_MERCHANT_CITY = MerchantPresentedModeCodes.ID_MERCHANT_CITY;
  private static final String CODE_MERCHANT_ACCOUNT_INFO_START = MerchantPresentedModeCodes.ID_MERCHANT_ACCOUNT_INFORMATION_RESERVED_RANGE_START;
  private static final String CODE_DECODE = "DECODE";

  private static final String EXPECTED_PAYLOAD_FORMAT = "01";
  private static final int CRC_LENGTH = 4;
  private static final int MIN_MPM_LENGTH = 4;

  /**
   * Validates an MPM QR code string by performing all validation checks and
   * collecting all errors into a single ValidationResult.
   *
   * @param mpmString the MPM QR code string to validate
   * @return a ValidationResult containing all validation errors
   */
  public static ValidationResult validateMpm(final String mpmString) {
    final List<Error> errors = new ArrayList<>();

    validatePayloadFormatIndicator(mpmString, errors);
    validateCrc16(mpmString, errors);
    validateRequiredFields(mpmString, errors);

    if (errors.isEmpty()) {
      return ValidationResult.ok();
    }

    return ValidationResult.fail(errors);
  }

  /**
   * Validates that the Payload Format Indicator is present and has value "01".
   * This is the first data object in the MPM QR code (tag "00").
   *
   * @param mpmString the MPM QR code string
   * @param errors the list to collect validation errors
   */
  static void validatePayloadFormatIndicator(final String mpmString, final List<Error> errors) {
    if (StringUtils.isBlank(mpmString)) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        "MPM string is empty or blank",
        CODE_PAYLOAD_FORMAT_INDICATOR,
        StringUtils.EMPTY));
      return;
    }

    if (mpmString.length() < 4) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        "MPM string is too short to contain PayloadFormatIndicator",
        CODE_PAYLOAD_FORMAT_INDICATOR,
        mpmString.length()));
      return;
    }

    final String tag = mpmString.substring(0, 2);

    if (!MerchantPresentedModeCodes.ID_PAYLOAD_FORMAT_INDICATOR.equals(tag)) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        String.format("PayloadFormatIndicator tag must be '%s'", MerchantPresentedModeCodes.ID_PAYLOAD_FORMAT_INDICATOR),
        CODE_PAYLOAD_FORMAT_INDICATOR,
        tag));
      return;
    }

    final String lengthStr = mpmString.substring(2, 4);

    if (!StringUtils.isNumeric(lengthStr)) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        "PayloadFormatIndicator length must be numeric",
        CODE_PAYLOAD_FORMAT_INDICATOR,
        lengthStr));
      return;
    }

    final int length = Integer.parseInt(lengthStr);

    if (mpmString.length() < 4 + length) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        "MPM string is too short for PayloadFormatIndicator value",
        CODE_PAYLOAD_FORMAT_INDICATOR,
        mpmString.length()));
      return;
    }

    final String value = mpmString.substring(4, 4 + length);

    if (!EXPECTED_PAYLOAD_FORMAT.equals(value)) {
      errors.add(Error.create(
        FIELD_PAYLOAD_FORMAT_INDICATOR,
        String.format("PayloadFormatIndicator value must be '%s'", EXPECTED_PAYLOAD_FORMAT),
        CODE_PAYLOAD_FORMAT_INDICATOR,
        value));
    }
  }

  /**
   * Validates that the CRC-16 checksum at the end of the MPM string matches
   * the calculated checksum of the preceding data.
   *
   * @param mpmString the MPM QR code string
   * @param errors the list to collect validation errors
   */
  static void validateCrc16(final String mpmString, final List<Error> errors) {
    if (StringUtils.isBlank(mpmString) || mpmString.length() < MIN_MPM_LENGTH) {
      errors.add(Error.create(
        FIELD_CRC,
        "Invalid EMV, size less than four",
        CODE_CRC,
        mpmString == null ? 0 : mpmString.length()));
      return;
    }

    final String providedCrc = StringUtils.right(mpmString, CRC_LENGTH);
    final String dataWithoutCrc = mpmString.substring(0, mpmString.length() - CRC_LENGTH);
    final int calculatedCrc = CRC.crc16(dataWithoutCrc.getBytes(StandardCharsets.UTF_8));
    final String expectedCrc = String.format("%04X", calculatedCrc);

    if (!expectedCrc.equalsIgnoreCase(providedCrc)) {
      errors.add(Error.create(
        FIELD_CRC,
        "Invalid CRC16",
        CODE_CRC,
        providedCrc));
    }
  }

  /**
   * Validates that all required fields are present in the MPM QR code.
   * Required fields include:
   * <ul>
   *   <li>Merchant Name (tag 59)</li>
   *   <li>Country Code (tag 58)</li>
   *   <li>Merchant Category Code (tag 52)</li>
   *   <li>Transaction Currency (tag 53)</li>
   *   <li>Merchant City (tag 60)</li>
   *   <li>At least one Merchant Account Information (tags 02-51)</li>
   * </ul>
   *
   * @param mpmString the MPM QR code string
   * @param errors the list to collect validation errors
   */
  static void validateRequiredFields(final String mpmString, final List<Error> errors) {
    if (StringUtils.isBlank(mpmString)) {
      return;
    }

    MerchantPresentedMode decoded = null;

    try {
      decoded = DecoderMpm.decode(mpmString, MerchantPresentedMode.class);
    } catch (final RuntimeException ex) {
      errors.add(Error.create(
        FIELD_DECODE,
        "Failed to decode MPM string: " + ex.getMessage(),
        CODE_DECODE,
        mpmString));
      return;
    }

    if (decoded == null) {
      return;
    }

    validateFieldPresent(
      decoded.getMerchantName(),
      FIELD_MERCHANT_NAME,
      CODE_MERCHANT_NAME,
      "MerchantName is mandatory",
      errors);

    validateFieldPresent(
      decoded.getCountryCode(),
      FIELD_COUNTRY_CODE,
      CODE_COUNTRY_CODE,
      "CountryCode is mandatory",
      errors);

    validateFieldPresent(
      decoded.getMerchantCategoryCode(),
      FIELD_MERCHANT_CATEGORY_CODE,
      CODE_MERCHANT_CATEGORY_CODE,
      "MerchantCategoryCode is mandatory",
      errors);

    validateFieldPresent(
      decoded.getTransactionCurrency(),
      FIELD_TRANSACTION_CURRENCY,
      CODE_TRANSACTION_CURRENCY,
      "TransactionCurrency is mandatory",
      errors);

    validateFieldPresent(
      decoded.getMerchantCity(),
      FIELD_MERCHANT_CITY,
      CODE_MERCHANT_CITY,
      "MerchantCity is mandatory",
      errors);

    validateMerchantAccountInformationPresent(decoded.getMerchantAccountInformation(), errors);
  }

  private static void validateFieldPresent(
      final TagLengthString field,
      final String fieldName,
      final String code,
      final String message,
      final List<Error> errors) {

    if (field == null || StringUtils.isBlank(field.getValue())) {
      errors.add(Error.create(
        fieldName,
        message,
        code,
        field == null ? null : field.getValue()));
    }
  }

  private static void validateMerchantAccountInformationPresent(
      final Map<String, ?> merchantAccountInformation,
      final List<Error> errors) {

    if (merchantAccountInformation == null || merchantAccountInformation.isEmpty()) {
      errors.add(Error.create(
        FIELD_MERCHANT_ACCOUNT_INFORMATION,
        "MerchantAccountInformation must have at least one entry",
        CODE_MERCHANT_ACCOUNT_INFO_START,
        0));
    }
  }

  /**
   * Merges multiple ValidationResult instances into a single one containing all errors.
   *
   * @param results the validation results to merge
   * @return a merged ValidationResult with all errors
   */
  public static ValidationResult mergeValidationResults(final ValidationResult... results) {
    final List<Error> allErrors = new ArrayList<>();

    for (final ValidationResult result : results) {
      if (result != null && !result.isValid()) {
        final Collection<Error> errors = result.getErrors();
        if (errors != null) {
          allErrors.addAll(errors);
        }
      }
    }

    if (allErrors.isEmpty()) {
      return ValidationResult.ok();
    }

    return ValidationResult.fail(allErrors);
  }

}
