package com.hms.modules.dicom;

import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.util.UUID;

import com.hms.modules.dicom.config.PacsProperties;
/**
 * Generates globally unique, syntactically valid DICOM UIDs (§34).
 *
 * <p>Default root is the reserved {@code 2.25} arc whose remaining components are the decimal
 * representation of a random UUID. Component UIDs are generated independently for study, series
 * and SOP levels so the identifier chain is never mixed. The root is configurable for deployments
 * that own a registered enterprise arc.</p>
 */
@Component
public class DicomUidFactory {

    private static final int MAX_UID_LENGTH = 64;

    private final String root;

    public DicomUidFactory(PacsProperties properties) {
        this.root = normalizeRoot(properties.getUidRoot());
    }

    public String newStudyUid() {
        return newUid();
    }

    public String newSeriesUid() {
        return newUid();
    }

    public String newSopUid() {
        return newUid();
    }

    private String newUid() {
        String suffix = new BigInteger(1, toBytes(UUID.randomUUID())).toString();
        String uid = root.isEmpty() ? "2.25." + suffix : root + "." + suffix;
        if (uid.length() > MAX_UID_LENGTH) {
            uid = uid.substring(0, MAX_UID_LENGTH);
        }
        return uid;
    }

    private static byte[] toBytes(UUID uuid) {
        byte[] bytes = new byte[16];
        long most = uuid.getMostSignificantBits();
        long least = uuid.getLeastSignificantBits();
        for (int index = 0; index < 8; index++) {
            bytes[index] = (byte) (most >>> (8 * (7 - index)));
            bytes[index + 8] = (byte) (least >>> (8 * (7 - index)));
        }
        return bytes;
    }

    private static String normalizeRoot(String root) {
        if (root == null || root.isBlank()) {
            return "2.25";
        }
        String candidate = root.trim();
        if (candidate.endsWith(".")) {
            candidate = candidate.substring(0, candidate.length() - 1);
        }
        if (!candidate.matches("[0-9]+(\\.[0-9]+)*")) {
            return "2.25";
        }
        return candidate;
    }
}
