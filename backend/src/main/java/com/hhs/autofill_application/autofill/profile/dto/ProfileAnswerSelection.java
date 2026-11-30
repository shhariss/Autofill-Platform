package com.hhs.autofill_application.autofill.profile.dto;

import com.hhs.autofill_application.common.util.InternalOnly;

@InternalOnly
public record ProfileAnswerSelection(
        Long autofillDataId,
        Long versionId,
        boolean enabled
) { }
