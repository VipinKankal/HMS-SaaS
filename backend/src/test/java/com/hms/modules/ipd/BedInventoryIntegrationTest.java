package com.hms.modules.ipd;

import com.hms.testing.PostgresTestDatabase;
import com.hms.common.exception.*;
import com.hms.modules.ipd.dto.request.*;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.ipd.service.*;
import com.hms.security.AuthenticatedUser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=none","logging.level.root=WARN","logging.level.org.hibernate.SQL=OFF","logging.level.org.springframework=INFO"})
@EnabledIf("databaseAvailable")
class BedInventoryIntegrationTest {
    static boolean databaseAvailable(){return PostgresTestDatabase.available();}
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){PostgresTestDatabase.configure(r);}
    @Autowired BedService service;
    @Autowired RoomService roomService;
    @Autowired WardService wardService;
    @Autowired WardRepository wards;
    @Autowired BedRepository beds;
    @Autowired BedAssignmentService allocation;
    @Autowired DischargeService dischargeService;
    @Autowired AdmissionRepository admissions;
    @Autowired BedAssignmentRepository assignments;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.hms.modules.pricing.service.IpdPricingService pricing;
    @Autowired IpdTariffSnapshots tariffSnapshots;
    @Autowired FacilitySetupService facilitySetup;
    UUID org=UUID.randomUUID(),branch=UUID.randomUUID(),user=UUID.randomUUID();
    @BeforeEach void admin(){persistBranch(branch);identity("HOSPITAL_ADMIN",branch,Set.of());}
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    void identity(String role,UUID assigned,Set<String> permissions){identity(user,role,assigned,permissions);}
    void identity(UUID actor,String role,UUID assigned,Set<String> permissions){var p=new AuthenticatedUser(actor,org,assigned,Set.of(role),permissions,0);SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p,null,List.of()));}
    void persistBranch(UUID id){
        jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Inventory', ?, ?, ?, 'Asia/Kolkata','INR','ACTIVE',now(),now()) on conflict (id) do nothing",org,org.toString(),org.toString().replace("-",""),org+"@inventory.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Inventory',?,'Asia/Kolkata','ACTIVE',now(),now()) on conflict (id) do nothing",id,org,id.toString());
    }
    UUID ward(UUID assigned,String status){Ward w=new Ward();w.setName("Isolated inventory Ward");w.setOrganizationId(org);w.setBranchId(assigned);w.setStatus(status);return wards.saveAndFlush(w).getId();}
    UUID room(UUID ward,int capacity){return roomService.create(new RoomRequest(ward,"R-"+UUID.randomUUID().toString().substring(0,8),"GENERAL","ACTIVE",null,"Ground Floor",capacity,"ANY",null,null)).id();}
    BedRequest request(UUID ward,UUID room,String number){return new BedRequest(room,ward,number,"STANDARD","AVAILABLE","ANY",Set.of("OXYGEN"),"Inventory test",true,null);}
    @Test void bothPlacementModesPersistWithoutAdmissionsOrPricingChanges(){
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,2);
        long admissionCount=jdbc.queryForObject("select count(*) from admissions",Long.class),priceCount=jdbc.queryForObject("select count(*) from service_price_versions",Long.class);
        var direct=service.create(request(ward,null," B1 "));var inside=service.create(request(ward,room,"B2"));
        assertThat(direct.roomId()).isNull();assertThat(direct.wardId()).isEqualTo(ward);assertThat(direct.bedNumber()).isEqualTo("B1");assertThat(inside.roomId()).isEqualTo(room);
        assertThat(service.get(inside.id()).equipment()).containsExactly("OXYGEN");assertThat(service.get(direct.id()).wardName()).isEqualTo("Isolated inventory Ward");
        assertThat(jdbc.queryForObject("select count(*) from admissions",Long.class)).isEqualTo(admissionCount);assertThat(jdbc.queryForObject("select count(*) from service_price_versions",Long.class)).isEqualTo(priceCount);
    }
    @Test void oneBedSubmissionCreatesExactlyOneBed(){
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,3);
        long before=beds.countByRoomIdAndDeletedAtIsNull(room);

        var created=service.create(request(ward,room,"ONE-BED"));

        assertThat(created.id()).isNotNull();
        assertThat(beds.countByRoomIdAndDeletedAtIsNull(room)).isEqualTo(before+1);
        assertThat(beds.findById(created.id())).isPresent();
    }
    @Test void foreignBranchAndOrganizationAndInactiveWardsAreRejected(){
        UUID foreign=ward(UUID.randomUUID(),"ACTIVE"),inactive=ward(branch,"INACTIVE");
        assertThatThrownBy(()->service.create(request(foreign,null,"B1"))).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(()->service.create(request(inactive,null,"B1"))).isInstanceOf(ConflictException.class);
        UUID other=ward(branch,"ACTIVE");Ward w=wards.findById(other).orElseThrow();w.setOrganizationId(UUID.randomUUID());wards.saveAndFlush(w);
        assertThatThrownBy(()->service.create(request(other,null,"B1"))).isInstanceOf(AuthorizationException.class);
    }
    @Test void crossWardRoomAndUnavailableRoomAreRejected(){
        UUID own=ward(branch,"ACTIVE"),other=ward(branch,"ACTIVE"),room=room(own,1);
        assertThatThrownBy(()->service.create(request(other,room,"B1"))).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(()->service.create(new BedRequest(room,own,"B1","UNKNOWN","AVAILABLE"))).isInstanceOf(BusinessValidationException.class);
        for(String state:List.of("OCCUPIED","RESERVED","CLEANING"))assertThatThrownBy(()->service.create(new BedRequest(room,own,"B1","STANDARD",state))).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(()->service.create(new BedRequest(room,own,"B1","STANDARD","AVAILABLE","ANY",Set.of("UNKNOWN"),null,true,null))).isInstanceOf(BusinessValidationException.class);
    }
    @Test void uniquenessIsBranchWideAndDatabaseEnforced(){
        UUID ward=ward(branch,"ACTIVE"),other=ward(branch,"ACTIVE");service.create(request(ward,null,"B1"));
        assertThatThrownBy(()->service.create(request(other,null," b1 "))).isInstanceOf(ConflictException.class);
        assertThatThrownBy(()->jdbc.update("insert into beds(id,organization_id,branch_id,ward_id,bed_number,active) values (?,?,?,?,?,true)",UUID.randomUUID(),org,branch,other," B1 ")).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        UUID secondBranch=UUID.randomUUID();persistBranch(secondBranch);UUID secondWard=ward(secondBranch,"ACTIVE");identity("HOSPITAL_ADMIN",secondBranch,Set.of());assertThat(service.create(request(secondWard,null,"B1")).id()).isNotNull();
    }
    void concurrent(Callable<Boolean> operation) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
        Callable<Boolean> guarded=()->{admin();ready.countDown();start.await(10,TimeUnit.SECONDS);try{return operation.call();}finally{clear();}};
        try{Future<Boolean> a=pool.submit(guarded),b=pool.submit(guarded);assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();assertThat(List.of(a.get(25,TimeUnit.SECONDS),b.get(25,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);}finally{start.countDown();pool.shutdownNow();}
    }
    @Test void concurrentCreationCannotOverfillRoom() throws Exception {
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,1);
        concurrent(()->{try{service.create(request(ward,room,"B-"+UUID.randomUUID().toString().substring(0,8)));return true;}catch(ConflictException e){return false;}});
        assertThat(beds.countByRoomId(room)).isEqualTo(1);
    }
    @Test void incompleteSetupRemainsInProgress() {
        UUID ward = wardService.create(new WardRequest("Pending setup Ward", null, "GENERAL", "ACTIVE")).id();
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("IN_PROGRESS");
        room(ward, 4);
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("IN_PROGRESS");
    }

    @Test void failedBedCreationDoesNotCompleteSetup() {
        UUID ward = wardService.create(new WardRequest("Pending setup Ward", null, "GENERAL", "ACTIVE")).id();
        UUID room = room(ward, 4);

        assertThatThrownBy(() -> service.create(new BedRequest(
                room, ward, "INVALID-BED", "UNKNOWN", "AVAILABLE")))
                .isInstanceOf(BusinessValidationException.class);

        assertThat(facilitySetup.get().setupStatus()).isEqualTo("IN_PROGRESS");
    }

    @Test void ownerCatalogShowsWardRoomAndBedOnlyAfterSetupCompletes() {
        UUID wardId = wardService.create(new WardRequest("Pending setup Ward", null, "GENERAL", "ACTIVE")).id();
        UUID roomId = room(wardId, 4);
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("IN_PROGRESS");

        identity("HOSPITAL_OWNER", branch, Set.of());
        assertThat(ownerCatalogContains("IPD_WARD", wardId)).isFalse();
        assertThat(ownerCatalogContains("IPD_ROOM", roomId)).isFalse();

        admin();
        var bed = service.create(request(wardId, roomId, "B1"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");

        identity("HOSPITAL_OWNER", branch, Set.of());
        assertThat(ownerCatalogContains("IPD_WARD", wardId)).isTrue();
        assertThat(ownerCatalogContains("IPD_ROOM", roomId)).isTrue();
        assertThat(ownerCatalogContains("IPD_BED", bed.id())).isTrue();
    }

    @Test void newBedsBecomeVisibleAutomaticallyWithoutHidingExistingBeds(){
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,4);
        var existing=service.create(request(ward,room,"B1"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");
        identity("HOSPITAL_OWNER",branch,Set.of());
        assertThat(ownerCatalogContainsBed(existing.id())).isTrue();

        admin();
        var addition=service.create(request(ward,room,"B2"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");
        identity("HOSPITAL_OWNER",branch,Set.of());
        assertThat(ownerCatalogContainsBed(existing.id())).isTrue();
        assertThat(ownerCatalogContainsBed(addition.id())).isTrue();
    }

    @Test void incrementalRoomSetupKeepsExistingInventoryVisibleAndDraftPrivateUntilOneBedCompletesIt(){
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Inventory','Owner',?,'ACTIVE','ACTIVE',now(),now()) on conflict (id) do nothing",user,org,user+"@inventory.invalid");
        UUID wardId=wardService.create(new WardRequest("Completed Ward","GEN","GENERAL","ACTIVE")).id();
        UUID existingRoomId=room(wardId,4);
        var existingBed=service.create(request(wardId,existingRoomId,"EXISTING-B1"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");

        identity("HOSPITAL_OWNER",branch,Set.of());
        var initialBedCatalogRecord=ownerCatalogItem("IPD_BED",existingBed.id());
        UUID existingWardSetupId=jdbc.queryForObject("select facility_setup_id from wards where id=?",UUID.class,wardId);
        UUID existingRoomSetupId=jdbc.queryForObject("select facility_setup_id from rooms where id=?",UUID.class,existingRoomId);
        UUID existingBedSetupId=jdbc.queryForObject("select facility_setup_id from beds where id=?",UUID.class,existingBed.id());
        Integer existingBedPriceVersions=jdbc.queryForObject(
                "select count(*) from service_price_versions where organization_id=? and service_kind='IPD_BED' and service_id=?",
                Integer.class,org,existingBed.id());
        assertThat(ownerCatalogContains("IPD_WARD",wardId)).isTrue();
        assertThat(ownerCatalogContains("IPD_ROOM",existingRoomId)).isTrue();
        assertThat(ownerCatalogContainsBed(existingBed.id())).isTrue();

        admin();
        UUID newRoomId=room(wardId,2);
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("IN_PROGRESS");
        assertThat(roomService.list(null,null,0,20).content()).extracting(room -> room.id()).contains(newRoomId);

        identity(UUID.randomUUID(),"HOSPITAL_ADMIN",branch,Set.of());
        assertThat(roomService.list(null,null,0,20).content()).extracting(room -> room.id())
                .contains(existingRoomId).doesNotContain(newRoomId);
        assertThatThrownBy(()->roomService.get(newRoomId)).isInstanceOf(ResourceNotFoundException.class);
        identity("HOSPITAL_OWNER",branch,Set.of());
        assertThat(ownerCatalogContains("IPD_WARD",wardId)).isTrue();
        assertThat(ownerCatalogContains("IPD_ROOM",existingRoomId)).isTrue();
        assertThat(ownerCatalogContainsBed(existingBed.id())).isTrue();
        assertThat(ownerCatalogContains("IPD_ROOM",newRoomId)).isFalse();

        admin();
        long bedCountBefore=beds.countByRoomIdAndDeletedAtIsNull(newRoomId);
        var newBed=service.create(request(wardId,newRoomId,"NEW-B1"));
        assertThat(beds.countByRoomIdAndDeletedAtIsNull(newRoomId)).isEqualTo(bedCountBefore+1);
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");

        identity("HOSPITAL_OWNER",branch,Set.of());
        assertThat(ownerCatalogIds("IPD_WARD")).containsExactly(wardId);
        assertThat(ownerCatalogIds("IPD_ROOM")).containsExactlyInAnyOrder(existingRoomId,newRoomId);
        assertThat(ownerCatalogIds("IPD_BED")).containsExactlyInAnyOrder(existingBed.id(),newBed.id());
        var finalBedCatalogRecord=ownerCatalogItem("IPD_BED",existingBed.id());
        assertThat(finalBedCatalogRecord.get("applicable_price_version_id"))
                .isEqualTo(initialBedCatalogRecord.get("applicable_price_version_id"));
        assertThat(finalBedCatalogRecord.get("applicable_price"))
                .isEqualTo(initialBedCatalogRecord.get("applicable_price"));
        assertThat(jdbc.queryForObject("select facility_setup_id from wards where id=?",UUID.class,wardId))
                .isEqualTo(existingWardSetupId);
        assertThat(jdbc.queryForObject("select facility_setup_id from rooms where id=?",UUID.class,existingRoomId))
                .isEqualTo(existingRoomSetupId);
        assertThat(jdbc.queryForObject("select facility_setup_id from beds where id=?",UUID.class,existingBed.id()))
                .isEqualTo(existingBedSetupId);
        assertThat(jdbc.queryForObject(
                "select count(*) from service_price_versions where organization_id=? and service_kind='IPD_BED' and service_id=?",
                Integer.class,org,existingBed.id())).isEqualTo(existingBedPriceVersions);
    }

    private boolean ownerCatalogContainsBed(UUID bedId){
        return ownerCatalogContains("IPD_BED", bedId);
    }
    private boolean ownerCatalogContains(String kind, UUID serviceId){
        List<?> items=(List<?>)pricing.catalog(kind,branch,null,null,0,100).get("items");
        return items.stream().anyMatch(item->serviceId.equals(((Map<?,?>)item).get("service_id")));
    }
    private Map<?,?> ownerCatalogItem(String kind,UUID serviceId){
        List<?> items=(List<?>)pricing.catalog(kind,branch,null,null,0,100).get("items");
        return items.stream().map(item->(Map<?,?>)item)
                .filter(item->serviceId.equals(item.get("service_id"))).findFirst().orElseThrow();
    }
    private List<UUID> ownerCatalogIds(String kind){
        List<?> items=(List<?>)pricing.catalog(kind,branch,null,null,0,100).get("items");
        return items.stream().map(item->(UUID)((Map<?,?>)item).get("service_id")).toList();
    }
    @Test void concurrentDuplicateNumberAcrossWardsCannotBothSucceed() throws Exception {
        UUID first=ward(branch,"ACTIVE"),second=ward(branch,"ACTIVE");java.util.concurrent.atomic.AtomicInteger counter=new java.util.concurrent.atomic.AtomicInteger();
        concurrent(()->{UUID selected=counter.getAndIncrement()==0?first:second;try{service.create(request(selected,null,"B1"));return true;}catch(ConflictException e){return false;}});
        assertThat(service.list(null,null,null,0,100).totalElements()).isEqualTo(1);
    }
    @Test void adminAndReceptionistCannotBypassClinicalPermissionsAndInventoryIsScoped(){
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,2);var bed=service.create(request(ward,room,"B1"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");
        identity("RECEPTIONIST",branch,Set.of("RECEP_BED_VIEW"));
        assertThat(service.list(null,null,null,0,20).content()).extracting(b->b.id()).contains(bed.id());
        assertThatThrownBy(()->service.create(request(ward,null,"B2"))).isInstanceOf(AuthorizationException.class);
        Admission admission=new Admission();admission.setOrganizationId(org);admission.setBranchId(branch);admission.setStatus("ADMITTED");admission=admissions.saveAndFlush(admission);UUID admissionId=admission.getId();
        assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(AuthorizationException.class);
        admin();assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(AuthorizationException.class);
        identity("HOSPITAL_ADMIN",UUID.randomUUID(),Set.of());assertThatThrownBy(()->service.get(bed.id())).isInstanceOf(AuthorizationException.class);assertThat(service.list(null,null,null,0,20).content()).isEmpty();
    }
    @Test void inactiveBedsCannotBeAssignedAndDischargeRequiresCleaning(){
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Inventory','Owner',?,'ACTIVE','ACTIVE',now(),now()) on conflict (id) do nothing",user,org,user+"@inventory.invalid");
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,2);var bed=service.create(request(ward,room,"B1"));
        assertThat(facilitySetup.get().setupStatus()).isEqualTo("SETUP_COMPLETED");
        identity("HOSPITAL_OWNER",branch,Set.of());
        var preview=pricing.preview(new com.hms.modules.pricing.service.IpdPricingService.Batch("INITIAL",List.of(new com.hms.modules.pricing.service.IpdPricingService.Row("IPD_BED",bed.id(),branch,new java.math.BigDecimal("2400"),java.time.Instant.now().minusSeconds(1),"Owner approved inventory test tariff",null,null))));
        assertThat(preview.valid()).isTrue();pricing.publish(preview.operationId());admin();
        Admission admission=new Admission();admission.setOrganizationId(org);admission.setBranchId(branch);admission.setStatus("ADMITTED");UUID admissionId=admissions.saveAndFlush(admission).getId();
        service.changeStatus(bed.id(),"INACTIVE","Temporarily unavailable");
        identity("DOCTOR",branch,Set.of("IPD_BED_ASSIGN","IPD_BED_RELEASE"));
        assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(ConflictException.class);
        admin();service.changeStatus(bed.id(),"ACTIVE","Ready for assignment");identity("DOCTOR",branch,Set.of("IPD_BED_ASSIGN","IPD_BED_RELEASE"));allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null));
        admin();assertThatThrownBy(()->service.update(bed.id(),new BedRequest(null,ward,"B1","STANDARD","OCCUPIED","ANY",Set.of(),null,false,null))).isInstanceOf(ConflictException.class);
        identity("DOCTOR",branch,Set.of("IPD_BED_RELEASE"));
        assertThatThrownBy(()->allocation.releaseBed(admissionId,new BedReleaseRequest("DISCHARGE"))).isInstanceOf(BusinessValidationException.class);
        admin();
        assertThat(service.get(bed.id()).status()).isEqualTo("OCCUPIED");
        allocation.releaseActiveBedAt(admissionId,"DISCHARGE",java.time.Instant.now());
        assertThat(service.get(bed.id()).status()).isEqualTo("CLEANING");service.completeCleaning(bed.id());assertThat(service.get(bed.id()).status()).isEqualTo("AVAILABLE");assertThat(assignments.existsByBedId(bed.id())).isTrue();
        assertThatThrownBy(()->service.update(bed.id(),new BedRequest(null,ward,"RENAMED","STANDARD","AVAILABLE"))).isInstanceOf(ConflictException.class);
    }
    @Test void creatingDischargeDraftKeepsAdmissionAndBedOccupied(){
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Inventory','Owner',?,'ACTIVE','ACTIVE',now(),now()) on conflict (id) do nothing",user,org,user+"@inventory.invalid");
        UUID patientId=UUID.randomUUID();
        jdbc.update("insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'Inventory','Patient','ACTIVE',now(),now())",patientId,org,branch,patientId.toString());
        UUID ward=ward(branch,"ACTIVE"),room=room(ward,1);var bed=service.create(request(ward,room,"DRAFT-B1"));
        java.time.Instant admittedAt=java.time.Instant.now().minusSeconds(120);
        identity("HOSPITAL_OWNER",branch,Set.of());
        var preview=pricing.preview(new com.hms.modules.pricing.service.IpdPricingService.Batch("INITIAL",
                List.of(new com.hms.modules.pricing.service.IpdPricingService.Row("IPD_BED",bed.id(),branch,
                        new java.math.BigDecimal("2400"),java.time.Instant.now().minusSeconds(1),
                        "Discharge lifecycle integration tariff",null,null))));
        assertThat(preview.valid()).isTrue();pricing.publish(preview.operationId());
        var admissionPricing=pricing.preview(new com.hms.modules.pricing.service.IpdPricingService.Batch("INITIAL",
                List.of(new com.hms.modules.pricing.service.IpdPricingService.Row("IPD_ADMISSION",org,null,
                        new java.math.BigDecimal("500"),admittedAt.minusSeconds(60),
                        "Discharge lifecycle admission tariff",null,null))));
        assertThat(admissionPricing.valid()).isTrue();pricing.publish(admissionPricing.operationId());

        Admission admission=new Admission();admission.setOrganizationId(org);admission.setBranchId(branch);
        admission.setPatientId(patientId);admission.setAdmittedAt(admittedAt);admission.setStatus("ADMITTED");
        admission=admissions.saveAndFlush(admission);UUID admissionId=admission.getId();
        identity("HOSPITAL_ADMIN", branch, Set.of(
                "PATIENT_BILL_CREATE", "PATIENT_BILL_VIEW", "PATIENT_CHARGE_CREATE"));
        assertThat(tariffSnapshots.admission(admission).billId()).isNotNull();
        identity("DOCTOR",branch,Set.of(
                "IPD_BED_ASSIGN", "IPD_DISCHARGE", "PATIENT_BILL_CREATE", "PATIENT_BILL_VIEW"));
        allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null));
        var draft=dischargeService.create(admissionId,new DischargeRequest("NORMAL","Routine discharge","Patient",
                "SELF","+919876543210","Stable",null,"STABLE",null,null,java.time.Instant.now()));

        assertThat(draft.status()).isEqualTo("DRAFT");
        assertThat(admissions.findById(admissionId).orElseThrow().getStatus()).isEqualTo("ADMITTED");
        assertThat(assignments.findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(admissionId,"ACTIVE"))
                .isPresent();
        admin();
        assertThat(service.get(bed.id()).status()).isEqualTo("OCCUPIED");
        assertThat(jdbc.queryForObject("select count(*) from discharge_clearances where admission_id=? and status='PENDING'",
                Integer.class,admissionId)).isEqualTo(1);
    }
    @Test void receptionistOptionsExcludeBedsUnderInactiveRoomsAndWards(){
        UUID wardId=ward(branch,"ACTIVE");
        UUID firstRoom=room(wardId,2),secondRoom=room(wardId,2);
        var firstBed=service.create(request(wardId,firstRoom,"R1-B1"));
        var secondBed=service.create(request(wardId,secondRoom,"R2-B1"));

        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Inventory','Owner',?,'ACTIVE','ACTIVE',now(),now()) on conflict (id) do nothing",user,org,user+"@inventory.invalid");
        identity("HOSPITAL_OWNER",branch,Set.of());
        var preview=pricing.preview(new com.hms.modules.pricing.service.IpdPricingService.Batch(
                "INITIAL",List.of(new com.hms.modules.pricing.service.IpdPricingService.Row(
                        "IPD_WARD",wardId,branch,new java.math.BigDecimal("2400"),
                        java.time.Instant.now().minusSeconds(1),"Active parent availability test",null,null))));
        assertThat(preview.valid()).isTrue();
        pricing.publish(preview.operationId());

        admin();
        roomService.changeStatus(firstRoom,"INACTIVE","Deactivate test room");
        identity("RECEPTIONIST",branch,Set.of("RECEP_BED_VIEW"));
        var availableAfterRoomDeactivation=service.listAvailable(null,null,0,20).content();
        assertThat(availableAfterRoomDeactivation).extracting(b->b.id())
                .doesNotContain(firstBed.id()).contains(secondBed.id());

        admin();
        roomService.changeStatus(secondRoom,"INACTIVE","Deactivate test room");
        wardService.changeStatus(wardId,"INACTIVE","Deactivate test ward");
        identity("RECEPTIONIST",branch,Set.of("RECEP_BED_VIEW"));
        var availableAfterWardDeactivation=service.listAvailable(null,null,0,20).content();
        assertThat(availableAfterWardDeactivation).extracting(b->b.id())
                .doesNotContain(firstBed.id()).doesNotContain(secondBed.id());
    }
    @Test void filtersAndStaleEditProtectionUseCurrentBranch(){
        UUID ward=ward(branch,"ACTIVE");var bed=service.create(request(ward,null,"B1"));
        service.changeMaintenanceStatus(bed.id(),"MAINTENANCE","Equipment inspection");
        assertThatThrownBy(()->service.changeMaintenanceStatus(bed.id(),"MAINTENANCE","Duplicate transition")).isInstanceOf(ConflictException.class);
        var staleRequest = new BedRequest(
                null, ward, "B1", "STANDARD", null, "ANY", Set.of("OXYGEN"), "Inventory test", true,
                java.time.Instant.EPOCH);
        assertThatThrownBy(() -> service.update(bed.id(), staleRequest))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("changed since it was loaded");
        assertThat(service.list(null,ward,"MAINTENANCE","STANDARD",true,null,0,20).totalElements()).isEqualTo(1);
        assertThat(service.list(null,ward,"MAINTENANCE","STANDARD",true,"b1",0,20).totalElements()).isEqualTo(1);
        assertThat(service.listAvailable(null,ward,0,20).content()).isEmpty();
    }
}
