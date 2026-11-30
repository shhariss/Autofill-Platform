package com.hhs.autofill_application.autofill.service;

import com.hhs.autofill_application.autofill.enums.FieldControlType;
import com.hhs.autofill_application.common.exception.InvalidResourceStateException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class RepresentationFingerprintService {
    public String fingerprint(
            Long versionId,
            FieldControlType controlType,
            String optionSetFingerprint,
            List<String> responseValues
    ) {
        if (versionId == null) {
            log.error("Answer version ID is required to fingerprint a representation.");
            throw new InvalidResourceStateException("Answer version cannot be null");
        }

        if (controlType == null) {
            log.error("Control type is required to fingerprint a representation.");
            throw new InvalidResourceStateException("Control type cannot be null.");
        }

        if (responseValues == null) {
            log.error("Response values is required to fingerprint a representation.");
            throw new InvalidResourceStateException("Response values cannot be null.");
        }

        FingerprintWriter writer = FingerprintWriter.sha256();

        writer.add(versionId.toString());
        writer.add(controlType.name());
        writer.add(optionSetFingerprint);
        writer.add(Integer.toString(responseValues.size()));
        responseValues.forEach(writer::add);

        return writer.finish();
    }
}
