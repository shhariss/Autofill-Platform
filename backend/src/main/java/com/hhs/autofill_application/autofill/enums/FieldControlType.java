package com.hhs.autofill_application.autofill.enums;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.extern.slf4j.Slf4j;

/// The size can only be {@link AutofillLimits#FIELD_CONTROL_TYPE_MAX}
@Slf4j
public enum FieldControlType {
        TEXT,
        TEXTAREA,
        NUMBER,
        DATE,
        DATETIME,
        EMAIL,
        URL,
        SELECT,
        RADIO_GROUP,
        CHECKBOX,
        CHECKBOX_GROUP,
        CUSTOM,
        PASSWORD,
        UNKNOWN;

        static {
                for (FieldControlType controlType : FieldControlType.values()) {
                        if (controlType.name().length() > AutofillLimits.FIELD_CONTROL_TYPE_MAX) {
                                log.error(
                                        "FieldControlType name exceeds maximum length({}): {}",
                                        AutofillLimits.FIELD_CONTROL_TYPE_MAX,
                                        controlType.name()
                                );
                                throw new InvalidResourceStateException("Enum exceeds maximum length.");
                        }
                }
        }
}
