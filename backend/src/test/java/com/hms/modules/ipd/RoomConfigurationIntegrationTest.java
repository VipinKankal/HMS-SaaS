package com.hms.modules.ipd;

import com.hms.testing.PostgresTestDatabase;
import com.hms.common.exception.*;
import com.hms.modules.ipd.dto.request.RoomRequest;
import com.hms.modules.ipd.dto.request.BedRequest;
import com.hms.modules.ipd.repository.*;
import com.hms.modules.ipd.entity.Ward;
import com.hms.modules.ipd.service.*;
import com.hms.security.AuthenticatedUser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=none", "logging.level.root=WARN"})
@EnabledIf("databaseAvailable")
class RoomConfigurationIntegrationTest {
    static boolean databaseAvailable() { return PostgresTestDatabase.available(); }
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) { PostgresTestDatabase.configure(r); }
    @Autowired RoomService rooms;
    @Autowired BedService bedService;
    @Autowired WardRepository wards;
    @Autowired BedRepository beds;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    UUID organization = UUID.randomUUID(), branch = UUID.randomUUID(), user = UUID.randomUUID();
    @BeforeEach void authenticate() { persistBranch(branch); authenticate("HOSPITAL_ADMIN", branch); }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    void authenticate(String role, UUID assigned) {
        var principal = new AuthenticatedUser(user,organization,assigned,Set.of(role),Set.of(),0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
    }
    void persistBranch(UUID id) {
        jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values (?, 'Room integration', ?, ?, ?, 'Asia/Kolkata','INR','ACTIVE',now(),now()) on conflict (id) do nothing",
                organization, organization.toString(), organization.toString().replace("-", ""), organization + "@room-integration.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?,?,'Room integration',?,'Asia/Kolkata','ACTIVE',now(),now()) on conflict (id) do nothing",
                id, organization, id.toString());
    }
    UUID ward(UUID assigned, String status) {
        persistBranch(assigned);
        Ward w=new Ward(); w.setOrganizationId(organization); w.setBranchId(assigned); w.setName("Room integration ward"); w.setStatus(status);
        return wards.saveAndFlush(w).getId();
    }
    RoomRequest request(UUID ward, String number, int capacity, String status) {
        return new RoomRequest(ward,number,"GENERAL",status,"East Wing","Ground Floor",capacity,"ANY","OXYGEN","Integration test");
    }
    @Test void createsRoomWithoutBedsOrPricesAndScopesReads() {
        UUID ward=ward(branch,"ACTIVE");
        Long priceCount=jdbc.queryForObject("select count(*) from service_price_versions", Long.class);
        var created=rooms.create(request(ward,"101",2,"ACTIVE"));
        assertThat(created.actualBedCount()).isZero(); assertThat(beds.countByRoomId(created.id())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from service_price_versions",Long.class)).isEqualTo(priceCount);
        assertThat(rooms.get(created.id()).location()).isEqualTo("Ground Floor");
        authenticate("HOSPITAL_ADMIN",UUID.randomUUID());
        assertThatThrownBy(() -> rooms.get(created.id())).isInstanceOf(AuthorizationException.class);
        assertThat(rooms.list(null,null,0,20).content()).isEmpty();
    }
    @Test void rejectsForeignAndInactiveWardsAndUnauthorizedRoles() {
        UUID foreign=ward(UUID.randomUUID(),"ACTIVE"), inactive=ward(branch,"INACTIVE");
        assertThatThrownBy(() -> rooms.create(request(foreign,"101",1,"ACTIVE"))).isInstanceOf(AuthorizationException.class);
        assertThatThrownBy(() -> rooms.create(request(inactive,"101",1,"ACTIVE"))).isInstanceOf(ConflictException.class);
        authenticate("RECEPTIONIST",branch);
        assertThatThrownBy(() -> rooms.create(request(inactive,"101",1,"ACTIVE"))).isInstanceOf(AuthorizationException.class);
    }
    @Test void permitsSameNumberInDifferentWardsAndEnforcesCapacityAndDeactivation() {
        UUID ward=ward(branch,"ACTIVE"), other=ward(branch,"ACTIVE");
        var created=rooms.create(request(ward,"101",2,"ACTIVE"));
        assertThat(rooms.create(request(other,"101",1,"ACTIVE")).id()).isNotEqualTo(created.id());
        bedService.create(new BedRequest(created.id(),ward,"B1","STANDARD",null));
        bedService.create(new BedRequest(created.id(),ward,"B2","STANDARD",null));
        assertThatThrownBy(() -> rooms.update(created.id(),request(ward,"101",1,"ACTIVE"))).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> bedService.create(new BedRequest(created.id(),ward,"B3","STANDARD",null))).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> rooms.update(created.id(),request(ward,"101",2,"INACTIVE"))).isInstanceOf(ConflictException.class);
        assertThat(rooms.get(created.id()).actualBedCount()).isEqualTo(2);
    }
    @Test void wardAndBedListsStayInAssignedBranch() {
        UUID own=ward(branch,"ACTIVE"), foreign=ward(UUID.randomUUID(),"ACTIVE");
        assertThat(wardService.list(null,"ACTIVE",0,100).content()).extracting(w -> w.id()).contains(own).doesNotContain(foreign);
        assertThatThrownBy(() -> wardService.list(UUID.randomUUID(),"ACTIVE",0,20)).isInstanceOf(AuthorizationException.class);
    }
    @Autowired WardService wardService;

    @Test void staleTimestampCannotOverwriteACommittedEdit() {
        UUID ward=ward(branch,"ACTIVE");
        var created=rooms.create(request(ward,"101",2,"ACTIVE"));
        var loaded=rooms.get(created.id());
        var edit=new RoomRequest(ward,"101","PRIVATE","ACTIVE",null,"First Floor",2,"ANY",null,null,loaded.updatedAt());
        rooms.update(created.id(),edit);
        assertThatThrownBy(() -> rooms.update(created.id(),edit)).isInstanceOf(ConflictException.class);
        assertThat(rooms.get(created.id()).roomType()).isEqualTo("PRIVATE");
    }
    @Test void concurrentDuplicateCreatesCannotBothSucceed() throws Exception {
        UUID ward=ward(branch,"ACTIVE"); CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1);
        ExecutorService executor=Executors.newFixedThreadPool(2);
        Callable<Boolean> create=() -> { authenticate("HOSPITAL_ADMIN",branch); ready.countDown(); start.await(10,TimeUnit.SECONDS);
            try { rooms.create(request(ward," 101 ",1,"ACTIVE")); return true; }
            catch (ConflictException expected) { return false; } finally { clear(); }
        };
        try {
            Future<Boolean> first=executor.submit(create), second=executor.submit(create);
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue(); start.countDown();
            assertThat(List.of(first.get(20,TimeUnit.SECONDS),second.get(20,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
            assertThat(rooms.list(ward,null,0,20).totalElements()).isEqualTo(1);
        } finally { start.countDown(); executor.shutdownNow(); }
    }
}

