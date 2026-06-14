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

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.emv.qrcode.core.model.mpm.TagLengthString;
import com.emv.qrcode.model.mpm.MerchantAccountInformationReservedAdditional;
import com.emv.qrcode.model.mpm.MerchantAccountInformationTemplate;
import com.emv.qrcode.model.mpm.MerchantPresentedMode;

import br.com.fluentvalidator.context.Error;
import br.com.fluentvalidator.context.ValidationResult;

public class EmvQrCodeValidationServiceTest {

  private static final String VALID_MPM = "00020101021229300012D156000000000510A93FO3230Q31280012D15600000001030812345678520441115802CN5914BEST TRANSPORT6007BEIJING64200002ZH0104最佳运输0202北京540523.7253031565502016233030412340603***0708A60086670902ME91320016A0112233449988770708123456786304A13A";

  @Test
  public void testValidateMpmSuccess() {
    final ValidationResult result = EmvQrCodeValidationService.validateMpm(VALID_MPM);

    assertThat(result, notNullValue());
    assertThat(result.isValid(), equalTo(true));
    assertThat(result.getErrors(), hasSize(0));
  }

  @Test
  public void testValidateMpmWithNullString() {
    final ValidationResult result = EmvQrCodeValidationService.validateMpm(null);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasSize(2));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("PayloadFormatIndicator"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("MPM string is empty or blank"))));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("CRC"))));
  }

  @Test
  public void testValidateMpmWithEmptyString() {
    final ValidationResult result = EmvQrCodeValidationService.validateMpm("");

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("PayloadFormatIndicator"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("MPM string is empty or blank"))));
  }

  @Test
  public void testValidatePayloadFormatIndicatorWithWrongValue() {
    final String mpm = "000202" + VALID_MPM.substring(4);

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("PayloadFormatIndicator"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("PayloadFormatIndicator value must be '01'"))));
    assertThat(result.getErrors(), hasItem(hasProperty("attemptedValue", equalTo("02"))));
  }

  @Test
  public void testValidatePayloadFormatIndicatorWithWrongTag() {
    final String mpm = "010201" + VALID_MPM.substring(4);

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("PayloadFormatIndicator"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("PayloadFormatIndicator tag must be '00'"))));
  }

  @Test
  public void testValidateCrc16Invalid() {
    final String mpm = VALID_MPM.substring(0, VALID_MPM.length() - 4) + "FFFF";

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("CRC"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("Invalid CRC16"))));
    assertThat(result.getErrors(), hasItem(hasProperty("attemptedValue", equalTo("FFFF"))));
  }

  @Test
  public void testValidateCrc16TooShort() {
    final ValidationResult result = EmvQrCodeValidationService.validateMpm("000");

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("PayloadFormatIndicator"))));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("CRC"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("Invalid EMV, size less than four"))));
  }

  @Test
  public void testValidateRequiredFieldsMissingMerchantName() {
    final String mpm = buildMpmWithoutMerchantName();

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("MerchantName"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("MerchantName is mandatory"))));
  }

  @Test
  public void testValidateRequiredFieldsMissingCountryCode() {
    final String mpm = buildMpmWithoutCountryCode();

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    assertThat(result.getErrors(), hasItem(hasProperty("field", equalTo("CountryCode"))));
    assertThat(result.getErrors(), hasItem(hasProperty("message", equalTo("CountryCode is mandatory"))));
  }

  @Test
  public void testValidateRequiredFieldsMissingMultiple() {
    final String mpm = buildMpmWithMinimalFields();

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    final Collection<Error> errors = result.getErrors();

    boolean hasMerchantName = false;
    boolean hasCountryCode = false;
    boolean hasMerchantCategoryCode = false;
    boolean hasTransactionCurrency = false;
    boolean hasMerchantCity = false;
    boolean hasMerchantAccountInfo = false;

    for (final Error error : errors) {
      if ("MerchantName".equals(error.getField())) {
        hasMerchantName = true;
      }
      if ("CountryCode".equals(error.getField())) {
        hasCountryCode = true;
      }
      if ("MerchantCategoryCode".equals(error.getField())) {
        hasMerchantCategoryCode = true;
      }
      if ("TransactionCurrency".equals(error.getField())) {
        hasTransactionCurrency = true;
      }
      if ("MerchantCity".equals(error.getField())) {
        hasMerchantCity = true;
      }
      if ("MerchantAccountInformation".equals(error.getField())) {
        hasMerchantAccountInfo = true;
      }
    }

    assertThat("Missing MerchantName error", hasMerchantName, equalTo(true));
    assertThat("Missing CountryCode error", hasCountryCode, equalTo(true));
    assertThat("Missing MerchantCategoryCode error", hasMerchantCategoryCode, equalTo(true));
    assertThat("Missing TransactionCurrency error", hasTransactionCurrency, equalTo(true));
    assertThat("Missing MerchantCity error", hasMerchantCity, equalTo(true));
    assertThat("Missing MerchantAccountInformation error", hasMerchantAccountInfo, equalTo(true));
  }

  @Test
  public void testValidateMpmWithMultipleErrors() {
    final String mpm = "0102026304AABB";

    final ValidationResult result = EmvQrCodeValidationService.validateMpm(mpm);

    assertThat(result.isValid(), equalTo(false));
    final Collection<Error> errors = result.getErrors();

    boolean hasPayloadFormatError = false;
    boolean hasCrcError = false;

    for (final Error error : errors) {
      if ("PayloadFormatIndicator".equals(error.getField())) {
        hasPayloadFormatError = true;
      }
      if ("CRC".equals(error.getField())) {
        hasCrcError = true;
      }
    }

    assertThat("Should have PayloadFormatIndicator error", hasPayloadFormatError, equalTo(true));
    assertThat("Should have CRC error", hasCrcError, equalTo(true));
  }

  @Test
  public void testMergeValidationResultsAllValid() {
    final ValidationResult result1 = ValidationResult.ok();
    final ValidationResult result2 = ValidationResult.ok();

    final ValidationResult merged = EmvQrCodeValidationService.mergeValidationResults(result1, result2);

    assertThat(merged.isValid(), equalTo(true));
    assertThat(merged.getErrors(), hasSize(0));
  }

  @Test
  public void testMergeValidationResultsWithErrors() {
    final ValidationResult result1 = ValidationResult.ok();

    final List<Error> errors = new ArrayList<>();
    errors.add(Error.create("TestField", "Test error", "TEST", "value"));
    final ValidationResult result2 = ValidationResult.fail(errors);

    final ValidationResult merged = EmvQrCodeValidationService.mergeValidationResults(result1, result2);

    assertThat(merged.isValid(), equalTo(false));
    assertThat(merged.getErrors(), hasSize(1));
  }

  @Test
  public void testMergeValidationResultsMultipleErrors() {
    final List<Error> errors1 = new ArrayList<>();
    errors1.add(Error.create("Field1", "Error 1", "00", "val1"));
    final ValidationResult result1 = ValidationResult.fail(errors1);

    final List<Error> errors2 = new ArrayList<>();
    errors2.add(Error.create("Field2", "Error 2", "63", "val2"));
    final ValidationResult result2 = ValidationResult.fail(errors2);

    final ValidationResult merged = EmvQrCodeValidationService.mergeValidationResults(result1, result2);

    assertThat(merged.isValid(), equalTo(false));
    assertThat(merged.getErrors(), hasSize(2));
  }

  private String buildMpmWithoutMerchantName() {
    final MerchantAccountInformationTemplate merchantAccountInfo = buildMerchantAccountInformation();

    final MerchantPresentedMode mode = new MerchantPresentedMode();
    mode.setPayloadFormatIndicator("01");
    mode.setPointOfInitiationMethod("12");
    mode.setMerchantCategoryCode("4111");
    mode.setTransactionCurrency("156");
    mode.setCountryCode("CN");
    mode.setMerchantCity("BEIJING");
    mode.addMerchantAccountInformation(merchantAccountInfo);

    return mode.toString();
  }

  private String buildMpmWithoutCountryCode() {
    final MerchantAccountInformationTemplate merchantAccountInfo = buildMerchantAccountInformation();

    final MerchantPresentedMode mode = new MerchantPresentedMode();
    mode.setPayloadFormatIndicator("01");
    mode.setPointOfInitiationMethod("12");
    mode.setMerchantCategoryCode("4111");
    mode.setTransactionCurrency("156");
    mode.setMerchantName("BEST TRANSPORT");
    mode.setMerchantCity("BEIJING");
    mode.addMerchantAccountInformation(merchantAccountInfo);

    return mode.toString();
  }

  private String buildMpmWithMinimalFields() {
    final MerchantPresentedMode mode = new MerchantPresentedMode();
    mode.setPayloadFormatIndicator("01");
    mode.setPointOfInitiationMethod("12");
    return mode.toString();
  }

  private MerchantAccountInformationTemplate buildMerchantAccountInformation() {
    final TagLengthString paymentNetworkSpecific = new TagLengthString();
    paymentNetworkSpecific.setTag("01");
    paymentNetworkSpecific.setValue("abcd");

    final MerchantAccountInformationReservedAdditional value = new MerchantAccountInformationReservedAdditional();
    value.setGloballyUniqueIdentifier("hoge");
    value.addPaymentNetworkSpecific(paymentNetworkSpecific);

    final MerchantAccountInformationTemplate template = new MerchantAccountInformationTemplate();
    template.setValue(value);
    template.setTag("29");
    return template;
  }

}
