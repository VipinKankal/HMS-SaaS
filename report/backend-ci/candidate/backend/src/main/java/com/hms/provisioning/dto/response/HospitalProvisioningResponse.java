package com.hms.modules.provisioning.dto.response;

import java.util.List;
import java.util.UUID;

public record HospitalProvisioningResponse(UUID organizationId, List<UUID> branchIds,
                                           List<UUID> subscriptionIds, UUID ownerInvitationId,
                                           String flow, String status, String hospitalLoginUrl,
                                           String invitationDeliveryStatus) { }
