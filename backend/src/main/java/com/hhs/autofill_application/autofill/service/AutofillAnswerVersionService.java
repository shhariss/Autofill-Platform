package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.common.AutofillLimits;
import com.hhs.autofill_application.autofill.dto.context.AutofillContext;
import com.hhs.autofill_application.autofill.dto.version.AnswerVersionResponse;
import com.hhs.autofill_application.autofill.dto.version.CreateAnswerVersionRequest;
import com.hhs.autofill_application.autofill.entity.AutofillData;
import com.hhs.autofill_application.autofill.entity.AutofillDataRepresentation;
import com.hhs.autofill_application.autofill.entity.AutofillDataVersion;
import com.hhs.autofill_application.autofill.entity.FieldObservation;
import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataRepresentationRepository;
import com.hhs.autofill_application.autofill.repository.AutofillDataVersionRepository;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import com.hhs.autofill_application.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AutofillAnswerVersionService {
    private final AutofillDataRepository dataRepository;
    private final AutofillDataVersionRepository versionRepository;
    private final AutofillDataRepresentationRepository representationRepository;
    private final RepresentationFingerprintService fingerprintService;
    private final AutofillResponseResolver responseResolver;
    private final FieldNormalizer fieldNormalizer;

    @Transactional(readOnly = true)
    public List<AnswerVersionResponse> list(AutofillContext context, Long dataId) {
        AutofillData data = findOwned(context, dataId);

        return versionRepository
                .findByAutofillData_IdOrderByVersionNumberDesc(dataId)
                .stream()
                .map(version -> toResponse(data, version))
                .toList();
    }

    @Transactional
    public AnswerVersionResponse create(
            AutofillContext context,
            Long dataId,
            CreateAnswerVersionRequest request
    ) {
        // Lock the stable field so two requests cannot allocate the same version number.
        AutofillData data = lockOwned(context, dataId);
        List<String> values = validatedCopy(request.responseValues());

        AutofillDataRepresentation source = representationRepository
                .findByIdAndVersion_AutofillData_IdAndVersion_AutofillData_User_Id(
                        request.sourceRepresentationId(), dataId, context.userId()
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Source representation", request.sourceRepresentationId()
                ));

        FieldObservation observation = source.getSourceObservation();

        if (observation == null
                || observation.getAutofillData() == null
                || !Objects.equals(observation.getAutofillData().getId(), dataId)
                || !responseResolver.isValidEditedAnswer(source, values)
        ) {
            throw new InvalidResourceStateException("Answer values are incompatible with the selected representation.");
        }

        int nextNumber = versionRepository
                .findFirstByAutofillData_IdOrderByVersionNumberDesc(dataId)
                .map(latest -> Math.addExact(latest.getVersionNumber(), 1))
                .orElse(1);

        AutofillDataVersion version = new AutofillDataVersion();

        version.setAutofillData(data);
        version.setVersionNumber(nextNumber);
        version.setDefaultValue(values.size() == 1 ? values.getFirst() : null);
        version = versionRepository.saveAndFlush(version);

        // Copy source metadata, not the old answer values or an HTML observation.
        AutofillDataRepresentation representation = new AutofillDataRepresentation();

        representation.setVersion(version);
        representation.setControlType(source.getControlType());
        representation.setSourceObservation(observation);
        representation.setOptionSetFingerprint(source.getOptionSetFingerprint());
        representation.setResponseValues(new ArrayList<>(values));
        representation.setRepresentationFingerprint(fingerprintService.fingerprint(
                version.getId(), source.getControlType(), source.getOptionSetFingerprint(), values
        ));
        representationRepository.save(representation);

        // Keep the managed collections consistent for subsequent use in this transaction.
        version.getRepresentations().add(representation);
        data.getVersions().add(version);

        if (request.makeCurrent())
            data.setCurrentVersion(version);

        // Force inserts and populate generated IDs / timestamps before returning.
        representationRepository.flush();
        return toResponse(data, version);
    }

    @Transactional
    public AnswerVersionResponse selectCurrent(
            AutofillContext context,
            Long dataId,
            Long versionId
    ) {
        AutofillData data = lockOwned(context, dataId);
        AutofillDataVersion version = versionRepository
                .findByIdAndAutofillData_Id(versionId, dataId)
                .orElseThrow(() -> new ResourceNotFoundException("Answer version", versionId));

        // No historical answers or representations are changed by this selection.
        data.setCurrentVersion(version);
        return toResponse(data, version);
    }

    private AutofillData findOwned(AutofillContext context, Long dataId) {
        return dataRepository
                .findByIdAndUser_Id(dataId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Autofill data", dataId));
    }

    private AutofillData lockOwned(AutofillContext context, Long dataId) {
        return dataRepository.findOwnedForVersionUpdate(dataId, context.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Autofill data", dataId));
    }

    private List<String> validatedCopy(List<String> submitted) {
        if (submitted == null
                || submitted.isEmpty()
                || submitted.size() > AutofillLimits.CURRENT_VALUES_MAX
                || submitted.stream().anyMatch(value -> value == null
                || value.isBlank()
                || value.length() > AutofillLimits.RESPONSE_VALUE_MAX)
                || new HashSet<>(submitted).size() != submitted.size()
        ) {
            throw new InvalidResourceStateException("Invalid answer values.");
        }
        return List.copyOf(submitted);
    }

    private AnswerVersionResponse.RepresentationResponse toRepresentationResponse(
            AutofillDataRepresentation representation
    ) {
        FieldObservation source = representation.getSourceObservation();

        boolean editable = source != null
                && source.getControlType() == representation.getControlType()
                && representation.getControlType() != FieldControlType.UNKNOWN;

        // Only expose selectable options, excluding placeholders and disabled choices.
        List<AnswerVersionResponse.OptionResponse> options =
                !editable
                        ? List.of()
                        : source.getOptions()
                        .stream()
                        .filter(fieldNormalizer::isAvailable)
                        .filter(option ->
                                option.getSubmittedValue() != null && !option.getSubmittedValue().isBlank()
                        )
                        .map(option ->
                                new AnswerVersionResponse.OptionResponse(
                                        option.getLabel(),
                                        option.getSubmittedValue()
                                )
                        )
                        .toList();

        return new AnswerVersionResponse.RepresentationResponse(
                representation.getId(),
                representation.getControlType(),
                List.copyOf(representation.getResponseValues()),
                editable,
                source != null && source.isMultiple(),
                source != null && source.isRequired(),
                options
        );
    }

    private AnswerVersionResponse toResponse(AutofillData data, AutofillDataVersion version) {
        return new AnswerVersionResponse(
                version.getId(),
                data.getId(),
                version.getVersionNumber(),
                data.getCurrentVersion() != null
                        && Objects.equals(data.getCurrentVersion().getId(), version.getId()),
                version.getDefaultValue(),
                version.getCreatedAt(),
                version.getRepresentations()
                        .stream()
                        .map(this::toRepresentationResponse)
                        .toList()
        );
    }
}
