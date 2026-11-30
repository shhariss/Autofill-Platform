package com.hhs.autofill_application.autofill.dto.context;

import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.common.util.InternalOnly;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@InternalOnly
// This is a trusted execution context, not meant publicly
public record AutofillContext(Long userId) {
    public AutofillContext {
        if (userId == null || userId <= 0) {
            log.error("userId is null or zero");
            throw new InvalidResourceStateException("A valid user ID is required.");
        }
    }
}
