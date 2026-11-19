package com.hms.modules.ipd;

import com.hms.testing.PostgresTestDatabase;
import com.hms.common.exception.*;
import com.hms.modules.ipd.dto.request.*;
import com.hms.modules.ipd.entity.*;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.ipd.service.*;
import com.hms.modules.receptionist.service.ReceptionistIpdReadService;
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
    @Autowired WardRepository wards;
    @Autowired BedRepository beds;
    @Autowired BedAssignmentService allocation;
    @Autowired AdmissionRepository admissions;
    @Autowired BedAssignmentRepository assignments;
    @Autowired ReceptionistIpdReadService reception;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.hms.modules.pricing.service.IpdPricingService pricing;
    UUID org=UUID.randomUUID(),branch=UUID.randomUUID(),user=UUID.randomUUID();
    @BeforeEach void admin(){identity("HOSPITAL_ADMIN",branch,Set.of());}
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    void identity(String role,UUID assigned,Set<String> permissions){var p=new AuthenticatedUser(user,org,assigned,Set.of(role),permissions,0);SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p,null,List.of()));}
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
        UUID secondBranch=UUID.randomUUID(),secondWard=ward(secondBranch,"ACTIVE");identity("HOSPITAL_ADMIN",secondBranch,Set.of());assertThat(service.create(request(secondWard,null,"B1")).id()).isNotNull();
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
    @Test void concurrentDuplicateNumberAcrossWardsCannotBothSucceed() throws Exception {
        UUID first=ward(branch,"ACTIVE"),second=ward(branch,"ACTIVE");java.util.concurrent.atomic.AtomicInteger counter=new java.util.concurrent.atomic.AtomicInteger();
        concurrent(()->{UUID selected=counter.getAndIncrement()==0?first:second;try{service.create(request(selected,null,"B1"));return true;}catch(ConflictException e){return false;}});
        assertThat(service.list(null,null,null,0,100).totalElements()).isEqualTo(1);
    }
    @Test void adminAndReceptionistCannotBypassClinicalPermissionsAndInventoryIsScoped(){
        UUID ward=ward(branch,"ACTIVE");var bed=service.create(request(ward,null,"B1"));
        identity("RECEPTIONIST",branch,Set.of("RECEP_BED_VIEW"));
        assertThat(reception.beds(null,0,20).content()).extracting(b->b.id()).contains(bed.id());
        assertThatThrownBy(()->service.create(request(ward,null,"B2"))).isInstanceOf(AuthorizationException.class);
        Admission admission=new Admission();admission.setOrganizationId(org);admission.setBranchId(branch);admission.setStatus("ADMITTED");admission=admissions.saveAndFlush(admission);UUID admissionId=admission.getId();
        assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(AuthorizationException.class);
        admin();assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(AuthorizationException.class);
        identity("HOSPITAL_ADMIN",UUID.randomUUID(),Set.of());assertThatThrownBy(()->service.get(bed.id())).isInstanceOf(AuthorizationException.class);assertThat(service.list(null,null,null,0,20).content()).isEmpty();
    }
    @Test void inactiveBedsCannotBeAssignedAndDischargeRequiresCleaning(){
        jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Inventory', ?, ?, ?, 'Asia/Kolkata','INR','ACTIVE',now(),now())",org, org.toString(), org.toString().replace("-",""), org+"@inventory.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Inventory',?,'Asia/Kolkata','ACTIVE',now(),now())",branch,org,branch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Inventory','Owner',?,'ACTIVE','ACTIVE',now(),now())",user,org,user+"@inventory.invalid");
        UUID ward=ward(branch,"ACTIVE");var bed=service.create(request(ward,null,"B1"));
        identity("HOSPITAL_OWNER",branch,Set.of());
        var preview=pricing.preview(new com.hms.modules.pricing.service.IpdPricingService.Batch("INITIAL",List.of(new com.hms.modules.pricing.service.IpdPricingService.Row("IPD_BED",bed.id(),branch,new java.math.BigDecimal("2400"),java.time.Instant.now().minusSeconds(1),"Owner approved inventory test tariff",null,null))));
        assertThat(preview.valid()).isTrue();pricing.publish(preview.operationId());admin();
        Admission admission=new Admission();admission.setOrganizationId(org);admission.setBranchId(branch);admission.setStatus("ADMITTED");UUID admissionId=admissions.saveAndFlush(admission).getId();
        service.changeStatus(bed.id(),"INACTIVE","Temporarily unavailable");
        identity("DOCTOR",branch,Set.of("IPD_BED_ASSIGN","IPD_BED_RELEASE"));
        assertThatThrownBy(()->allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null))).isInstanceOf(ConflictException.class);
        admin();service.changeStatus(bed.id(),"ACTIVE","Ready for assignment");identity("DOCTOR",branch,Set.of("IPD_BED_ASSIGN","IPD_BED_RELEASE"));allocation.assignBed(admissionId,new BedAssignmentRequest(bed.id(),null));
        admin();assertThatThrownBy(()->service.update(bed.id(),new BedRequest(null,ward,"B1","STANDARD","OCCUPIED","ANY",Set.of(),null,false,null))).isInstanceOf(ConflictException.class);
        identity("DOCTOR",branch,Set.of("IPD_BED_RELEASE"));allocation.releaseBed(admissionId,new BedReleaseRequest("DISCHARGE"));
        admin();assertThat(service.get(bed.id()).status()).isEqualTo("CLEANING");service.completeCleaning(bed.id());assertThat(service.get(bed.id()).status()).isEqualTo("AVAILABLE");assertThat(assignments.existsByBedId(bed.id())).isTrue();
        assertThatThrownBy(()->service.update(bed.id(),new BedRequest(null,ward,"RENAMED","STANDARD","AVAILABLE"))).isInstanceOf(ConflictException.class);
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
