package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.data.AutofillDataResponse;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepository;
import com.hhs.autofill_application.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AutofillDataManagementService {
    private final AutofillDataRepository repository;

    @Transactional(readOnly = true)
    public List<AutofillDataResponse> findAll(AutofillContext context) {
        return repository.findOwnedSummaries(context.userId());
    }

    @Transactional
    public void setEnabled(AutofillContext context, Long dataId, boolean enabled) {
        AutofillData data = repository.findOwnedForVersionUpdate(dataId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Autofill data", dataId));

        data.setEnabled(enabled);
    }
}
