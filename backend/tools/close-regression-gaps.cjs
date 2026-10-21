const fs = require('fs');
const root = require('path').resolve(__dirname, '..');
function edit(file, change) { const path = root + '/' + file; fs.writeFileSync(path, change(fs.readFileSync(path, 'utf8'))); }
edit('src/main/java/com/hms/modules/patient/controller/PatientFamilyRelationshipController.java', s => s
  .replace(' @GetMapping public', ' @io.swagger.v3.oas.annotations.Operation(summary="List patient family relationships",description="Lists family relationships within the authorized patient scope.")\n @GetMapping public')
  .replace(' @PostMapping public', ' @io.swagger.v3.oas.annotations.Operation(summary="Create patient family relationship",description="Creates a family relationship within the authorized patient scope.")\n @PostMapping public')
  .replace(' @DeleteMapping(', ' @io.swagger.v3.oas.annotations.Operation(summary="Remove patient family relationship",description="Removes a family relationship within the authorized patient scope.")\n @DeleteMapping('));
edit('src/test/java/com/hms/modules/staff/HospitalAdminStaffManagementIntegrationTests.java', s => s
  .replace('"roleCode", "DOCTOR"), 403, "ACCESS_DENIED");', '"roleCode", "DOCTOR"), 403, "STAFF_ONBOARDING_FORBIDDEN");')
  .replace('// A staff member in the other branch, onboarded by the organization-wide owner.\r\n        UUID branchBStaff = onboardStaff(owned.ownerToken(), owned, owned.branchB(), "DOCTOR");', '// Branch-B staff must be onboarded by that branch\'s administrator.\n        String branchBAdmin = provisionAdministrator(owned, owned.branchB());\n        UUID branchBStaff = onboardStaff(branchBAdmin, owned, owned.branchB(), "DOCTOR");')
  .replace('body("status", "SUSPENDED"), 403,', 'body("status", "SUSPENDED", "reason", "security boundary test"), 403,'));
edit('src/test/java/com/hms/modules/onboarding/Flow03HospitalOwnerBackendIntegrationTests.java', s => {
 const replaceTest=(name,nextName,body)=>{
   const start=s.lastIndexOf('    @Test',s.indexOf('void '+name+'('));
   const end=s.lastIndexOf('    @Test',s.indexOf('void '+nextName+'('));
   if(start<0||end<=start)throw Error(name);
   s=s.slice(0,start)+body+'\n\n'+s.slice(end);
 };
 replaceTest('onboardingInvitationIsLockedUntilVerifiedPaymentAndRecipientIsImmutable','failedPaymentKeepsInvitationLocked',`    @Test
    void onboardingInvitationIsLockedUntilVerifiedPaymentAndRecipientIsImmutable() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                branchRequest(env, "East Wing", code(UUID.randomUUID()))));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        assertThat(onboarding.path("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(onboarding.path("adminEmail").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT status FROM branches WHERE id = ?", String.class,
                UUID.fromString(onboarding.path("branchId").asText()))).isEqualTo("INACTIVE");
        postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken, body("email", adminEmail))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error.code").value("INVITATION_LOCKED"));
        postJson("/api/v1/owner/onboarding/" + id + "/activate", ownerToken, null)
                .andExpect(status().isForbidden());
        postJson("/api/v1/owner/onboarding/" + id + "/activate", env.platformToken(), null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error.code").value("VISIT_COMPLETION_REQUIRED"));
        activateBranch(env, id);
        JsonNode invitation = okData(postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken,
                body("email", adminEmail.toUpperCase())));
        assertThat(invitation.path("adminEmail").asText()).isEqualTo(adminEmail);
        UUID invitationId = UUID.fromString(invitation.path("invitationId").asText());
        assertThat(jdbc.queryForObject("SELECT branch_id FROM hospital_owner_invitations WHERE id = ?",
                UUID.class, invitationId)).isEqualTo(UUID.fromString(onboarding.path("branchId").asText()));
        JsonNode replay = okData(postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken,
                body("email", "replacement@example.test")));
        assertThat(replay.path("invitationId").asText()).isEqualTo(invitationId.toString());
        assertThat(replay.path("adminEmail").asText()).isEqualTo(adminEmail);
    }`);
 // Keep the legacy payment compatibility exercise, but create a valid modern request first.
 s=s.replace(/body\("organizationId", env\.organization\(\), "branchName", "West Wing",[\s\S]*?"adminEmail", "admin-" \+ UUID\.randomUUID\(\) \+ "@example.test"\)\)\);/,
   'branchRequest(env, "West Wing", code(UUID.randomUUID()))));');
 const paymentMarker='        JsonNode payment = created(postJson("/api/v1/owner/onboarding/" + onboardingId + "/payment",';
 s=s.replace(paymentMarker,'        // Existing legacy pending-payment records remain supported.\n        jdbc.update("UPDATE branch_onboarding SET status = \'PENDING_PAYMENT\' WHERE id = ?", onboardingId);\n'+paymentMarker);
 s=s.replace('postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken, null)',
   'postJson("/api/v1/owner/onboarding/" + onboardingId + "/invitation", ownerToken, body("email", "pending@example.test"))');
 replaceTest('duplicateBranchCodeAndAdminEmailAreRejected','visitMeteringCountsIndependentAndFollowUpConsultationsButExcludesAmendmentsAndDuplicates',`    @Test
    void duplicateBranchCodeAndAdminEmailAreRejected() throws Exception {
        Env env = onboardHospital(1);
        String ownerToken = provisionOwner(env);
        String branchCode = code(UUID.randomUUID());
        JsonNode onboarding = created(postJson("/api/v1/owner/onboarding", ownerToken,
                branchRequest(env, "Block A", branchCode)));
        postJson("/api/v1/owner/onboarding", ownerToken, branchRequest(env, "Block B", branchCode))
                .andExpect(status().isConflict()).andExpect(jsonPath("error.code").value("BRANCH_CODE_ALREADY_EXISTS"));
        UUID id = UUID.fromString(onboarding.path("id").asText());
        activateBranch(env, id);
        postJson("/api/v1/owner/onboarding/" + id + "/invitation", ownerToken, body("email", env.ownerEmail()))
                .andExpect(status().isConflict()).andExpect(jsonPath("error.code").value("USER_EMAIL_EXISTS"));
    }`);
 s=s.replace(/body\("organizationId", first\.organization\(\), "branchName", "Secret Wing",[\s\S]*?"adminEmail", "admin-" \+ UUID\.randomUUID\(\) \+ "@example.test"\)\)\);/,
   'branchRequest(first, "Secret Wing", code(UUID.randomUUID()))));');
 s=s.replace('    private record Env(', `    private Map<String, Object> branchRequest(Env env, String name, String branchCode) {
        return body("organizationId", env.organization(), "branchName", name, "branchCode", branchCode,
                "branchType", "GENERAL", "phone", "9876543210", "addressLine1", "Test campus",
                "city", "Pune", "state", "Maharashtra", "postalCode", "411001",
                "visitContactName", "Test contact", "visitContactMobile", "9876543210", "planId", env.planId());
    }

    private void activateBranch(Env env, UUID id) throws Exception {
        okData(postJson("/api/v1/owner/onboarding/" + id + "/schedule-visit", env.platformToken(),
                body("visitDate", java.time.LocalDate.now().toString(), "notes", "Regression setup visit")));
        okData(postJson("/api/v1/owner/onboarding/" + id + "/complete-visit", env.platformToken(), body("notes", "Verified")));
        JsonNode activated = okData(postJson("/api/v1/owner/onboarding/" + id + "/activate", env.platformToken(), null));
        assertThat(activated.path("status").asText()).isEqualTo("APPROVED");
    }

    private record Env(`);
 return s;
});
