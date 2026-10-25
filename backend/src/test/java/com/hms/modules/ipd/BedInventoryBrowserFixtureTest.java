package com.hms.modules.ipd;

import com.hms.testing.PostgresTestDatabase;
import com.hms.security.rbac.service.TenantRoleProvisioner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import java.nio.file.*;
import java.util.*;

/** Opt-in fixture for a newly initialized, disposable loopback database only. */
@SpringBootTest(properties={"logging.level.root=ERROR","logging.level.org.springframework=ERROR","logging.level.org.hibernate=ERROR"})
@EnabledIfSystemProperty(named="hms.test.bed-e2e-fixture",matches=".+")
class BedInventoryBrowserFixtureTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){PostgresTestDatabase.configure(r);}
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired TenantRoleProvisioner roles;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper mapper;
    @Test void seedDisposableBrowserInventory() throws Exception {
        if (!"true".equals(System.getenv("E2E_ISOLATED"))) throw new IllegalStateException("Fixture requires E2E_ISOLATED=true");
        String password=System.getenv("HMS_E2E_FIXTURE_PASSWORD");
        if(password==null || password.length()<16)throw new IllegalStateException("Fixture password must be provided through the isolated runner environment");
        if(jdbc.queryForObject("select count(*) from organizations",Long.class)!=0)throw new IllegalStateException("Refusing to seed a nonempty organization database");
        UUID company=UUID.randomUUID(),org=UUID.randomUUID(),branch=UUID.randomUUID(),foreign=UUID.randomUUID(),plan=UUID.randomUUID();
        jdbc.update("insert into companies(id,name,code,email,timezone,currency_code,status,created_at,updated_at) values (?,'Inventory Browser Platform',?,'inventory-platform@example.test','UTC','INR','ACTIVE',now(),now())",company,"TEST-"+company);
        jdbc.update("insert into organizations(id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) values (?,?,'Inventory Browser Hospital',?,'inventory-hospital@example.test','UTC','INR','ACTIVE',now(),now())",org,company,"TEST-"+org);
        for(UUID b:List.of(branch,foreign))jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values (?,?,?,?,'UTC','ACTIVE',now(),now())",b,org,b.equals(branch)?"Main Inventory Branch":"Foreign Inventory Branch","TEST-"+b);
        jdbc.update("insert into plans(id,company_id,name,code,billing_cycle,price,currency_code,trial_days,status,created_at,updated_at) values (?,?,'Inventory test entitlement',?,'MONTHLY',0,'INR',0,'ACTIVE',now(),now())",plan,company,"TEST-"+plan);
        UUID feature=jdbc.query("select id from features where code='IPD_ENABLED'",rs->rs.next()?rs.getObject(1,UUID.class):null);
        if(feature==null){feature=UUID.randomUUID();jdbc.update("insert into features(id,code,name,status,created_at,updated_at) values (?,'IPD_ENABLED','Inpatient Care','ACTIVE',now(),now())",feature);}
        jdbc.update("insert into plan_features(id,plan_id,feature_id,enabled,created_at,updated_at) values (?,?,?,true,now(),now())",UUID.randomUUID(),plan,feature);
        for(UUID b:List.of(branch,foreign))jdbc.update("insert into subscriptions(id,organization_id,branch_id,plan_id,status,activation_workflow,start_at,current_period_start,current_period_end,price_snapshot,currency_code,created_at,updated_at) values (?,?,?,?,'ACTIVE','BED_E2E',now(),now(),now()+interval '30 days',0,'INR',now(),now())",UUID.randomUUID(),org,b,plan);
        String admin="bed-admin@example.test",reception="bed-reception@example.test";
        account(org,branch,admin,"HOSPITAL_ADMIN",password);account(org,branch,reception,"RECEPTIONIST",password);
        UUID ward=ward(org,branch),foreignWard=ward(org,foreign),room=room(org,branch,ward,"R-UI",2),capacityRoom=room(org,branch,ward,"R-CAP",1),foreignBed=UUID.randomUUID();
        jdbc.update("insert into beds(id,organization_id,branch_id,ward_id,bed_number,bed_type,status,active,created_at,updated_at) values (?,?,?,?,'FOREIGN-BED','STANDARD','AVAILABLE',true,now(),now())",foreignBed,org,foreign,foreignWard);
        Map<String,Object> data=new LinkedHashMap<>();data.put("branchId",branch);data.put("wardId",ward);data.put("roomId",room);data.put("capacityRoomId",capacityRoom);data.put("foreignWardId",foreignWard);data.put("foreignBedId",foreignBed);data.put("adminEmail",admin);data.put("receptionistEmail",reception);
        Path output=Path.of(System.getProperty("hms.test.bed-e2e-fixture")).toAbsolutePath().normalize();
        Path target=Path.of("target").toAbsolutePath().normalize();if(!output.startsWith(target))throw new IllegalArgumentException("Fixture output must stay under backend/target");
        Files.createDirectories(output.getParent());mapper.writeValue(output.toFile(),data);
    }
    void account(UUID org,UUID branch,String email,String code,String password){
        UUID user=UUID.randomUUID();jdbc.update("insert into users(id,organization_id,first_name,last_name,email,status,created_at,updated_at) values (?,?,'Inventory','Tester',?,'ACTIVE',now(),now())",user,org,email);
        jdbc.update("insert into user_credentials(id,user_id,password_hash,failed_attempts,password_changed_at,must_change_password,created_at,updated_at) values (?,?,?,0,now(),false,now(),now())",UUID.randomUUID(),user,encoder.encode(password));
        var role=roles.ensureRole(org,code);roles.ensureRoleAssignment(user,org,role.getId(),branch,user);roles.ensureBranchAssignment(user,org,branch,user);
    }
    UUID ward(UUID org,UUID branch){UUID id=UUID.randomUUID();jdbc.update("insert into wards(id,organization_id,branch_id,name,code,status,created_at,updated_at) values (?,?,?,'Inventory Ward',?,'ACTIVE',now(),now())",id,org,branch,"W-"+id.toString().substring(0,8));return id;}
    UUID room(UUID org,UUID branch,UUID ward,String number,int capacity){UUID id=UUID.randomUUID();jdbc.update("insert into rooms(id,organization_id,branch_id,ward_id,room_number,room_type,status,capacity,location,eligibility,created_at,updated_at) values (?,?,?,?,?,'GENERAL','ACTIVE',?,'Ground Floor','ANY',now(),now())",id,org,branch,ward,number,capacity);return id;}
}
