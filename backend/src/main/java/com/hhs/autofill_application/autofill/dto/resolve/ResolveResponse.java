package com.hhs.autofill_application.autofill.dto.resolve;

import java.util.List;

public record ResolveResponse(
        List<ResolvedField> fields
) { }
