package com.hhs.autofill_application.autofill.event;

import com.hhs.autofill_application.common.util.InternalOnly;

@InternalOnly
public record ObservationIndexRequestedEvent(
        Long observationId
) { }
