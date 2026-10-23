package com.hms.roles.superadmin.hospitals.dto;

import java.util.List;
import java.util.UUID;

public record HospitalProvisioningResponse(UUID organizationId, List<UUID> branchIds,
                                           List<UUID> subscriptionIds, UUID ownerInvitationId,
                                           String flow, String status, String hospitalLoginUrl,
                                           String invitationDeliveryStatus) { }
