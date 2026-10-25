package com.hms.modules.pricing.service;

import com.hms.testing.PostgresTestDatabase;
import com.hms.security.AuthenticatedUser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=none","logging.level.root=WARN","debug=false","logging.level.org.springframework=WARN"})
@EnabledIf("databaseAvailable")
class LaboratoryPricingIntegrationTest {
    static boolean databaseAvailable(){return PostgresTestDatabase.available();}
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){PostgresTestDatabase.configure(r);}
    @Autowired LaboratoryPricing pricing;
    @Autowired LaboratoryPricingAnalytics analytics;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.hms.modules.laboratory.service.LabOrderBillingService billing;
    @Autowired com.hms.modules.patientbilling.service.PatientBillService bills;
    UUID org,branch,user,test,patient;
    @BeforeEach void fixture(){
        UUID company=UUID.randomUUID();org=UUID.randomUUID();branch=UUID.randomUUID();user=UUID.randomUUID();test=UUID.randomUUID();patient=UUID.randomUUID();
        jdbc.update("insert into companies(id,name,code,email,timezone,currency_code,status,created_at,updated_at) values(?,'Lab test',?,?,'Asia/Kolkata','INR','ACTIVE',now(),now())",company,company.toString(),company+"@test.invalid");
        jdbc.update("insert into organizations(id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) values(?,?,'Hospital',?,?,'Asia/Kolkata','INR','ACTIVE',now(),now())",org,company,org.toString(),org+"@test.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",branch,org,branch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,status,created_at,updated_at) values(?,?,'Lab','Owner',?,'ACTIVE',now(),now())",user,org,user+"@test.invalid");
        jdbc.update("insert into patients(id,organization_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,'Lab','Patient','ACTIVE',now(),now())",patient,org,patient.toString());
        jdbc.update("insert into lab_test_masters(id,organization_id,name,code,status,created_at,updated_at) values(?,?,'CBC',?,'ACTIVE',now(),now())",test,org,test.toString());
        authenticate("HOSPITAL_OWNER",org,branch);
    }
    void authenticate(String role,UUID tenant,UUID scope){
        var principal=new AuthenticatedUser(user,null,tenant,scope,Set.of(role),Set.of("PATIENT_BILL_CREATE","PATIENT_BILL_VIEW","PATIENT_BILL_ISSUE"),0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    LaboratoryPricing.Row row(UUID scope,String amount,Instant at,UUID base){return new LaboratoryPricing.Row(test,scope,new BigDecimal(amount),null,null,at,"Approved price",base);}
    void publish(LaboratoryPricing.Row row){var preview=pricing.preview(List.of(row));assertThat(preview.valid()).as(preview.rows().toString()).isTrue();pricing.publish(preview.operationId());}
    @Test void centralOverrideFutureAndImmutableHistory(){
        Instant now=Instant.now();publish(row(null,"100",now.minusSeconds(2),null));
        var central=pricing.resolve(org,test,branch,now);assertThat(central.rate()).isEqualByComparingTo("100");
        publish(row(branch,"120",now.plusSeconds(3600),null));
        assertThat(pricing.resolve(org,test,branch,now).rate()).isEqualByComparingTo("100");
        assertThat(pricing.resolve(org,test,branch,now.plusSeconds(3601)).rate()).isEqualByComparingTo("120");
        assertThat(pricing.catalog(branch,null).getFirst().get("current_price")).isEqualTo(new BigDecimal("100.0000"));
        assertThatThrownBy(()->jdbc.update("update service_price_versions set price=1 where id=?",central.versionId())).hasMessageContaining("immutable");
    }
    @Test void staleBranchPreviewDetectsCentralPriceChange(){
        Instant now=Instant.now();publish(row(null,"100",now.minusSeconds(10),null));
        UUID base=pricing.resolve(org,test,branch,now).versionId();
        var preview=pricing.previewAdjustments(List.of(new LaboratoryPricing.Adjustment(test,branch,"PERCENT_INCREASE",BigDecimal.TEN,now.plusSeconds(10),"Branch revision",null)));
        publish(row(null,"200",now.minusSeconds(1),base));
        assertThatThrownBy(()->pricing.publish(preview.operationId())).hasMessageContaining("Effective price changed");
        assertThat(pricing.history(test,branch)).isEmpty();
    }
    @Test void concurrentPublicationAndRetryCreateOneVersion() throws Exception {
        var a=pricing.preview(List.of(row(null,"100",Instant.now().minusSeconds(1),null)));
        var b=pricing.preview(List.of(row(null,"200",Instant.now().minusSeconds(1),null)));
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try{
            List<Future<Boolean>> results=new ArrayList<>();
            for(UUID op:List.of(a.operationId(),b.operationId()))results.add(pool.submit(()->{authenticate("HOSPITAL_OWNER",org,branch);try{pricing.publish(op);return true;}catch(com.hms.common.exception.BusinessValidationException e){return false;}finally{clear();}}));
            int successes=0;for(var result:results)if(result.get(30,TimeUnit.SECONDS))successes++;
            assertThat(successes).isEqualTo(1);assertThat(pricing.history(test,null)).hasSize(1);
            UUID winner=jdbc.queryForObject("select operation_id from service_price_versions where service_id=? and lab_pricing",UUID.class,test);
            pricing.publish(winner);assertThat(pricing.history(test,null)).hasSize(1);
        }finally{pool.shutdownNow();}
    }
    @Test void tenantAndRoleChecksRejectPricingWrites(){
        authenticate("HOSPITAL_ADMIN",org,branch);assertThatThrownBy(()->pricing.preview(List.of(row(null,"1",Instant.now(),null)))).hasMessageContaining("HOSPITAL_OWNER");
        authenticate("HOSPITAL_OWNER",UUID.randomUUID(),branch);assertThatThrownBy(()->pricing.history(test,null)).hasMessageContaining("unavailable");
    }
    @Test void chargeAndInvoiceRetainOrderSnapshotAndAnalyticsReadRealRows(){
        Instant now=Instant.now();publish(row(null,"100",now.minusSeconds(10),null));
        var base=pricing.resolve(org,test,branch,now);UUID order=UUID.randomUUID(),item=UUID.randomUUID();
        jdbc.update("insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,order_number,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'ORDERED',now(),now(),now())",order,org,branch,patient,user,order.toString());
        jdbc.update("insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,test_code_snapshot,price_snapshot,pricing_version_id,status,created_at,updated_at) values(?,?,?,'CBC','CBC',100,?,'ORDERED',now(),now())",item,order,test,base.versionId());
        publish(row(null,"200",now.minusSeconds(1),base.versionId()));
        authenticate("RECEPTIONIST",org,branch);var charge=billing.createCharge(item);
        assertThat(billing.createCharge(item).getId()).isEqualTo(charge.getId());assertThat(charge.getUnitPrice()).isEqualByComparingTo("100");
        var bill=bills.create(new com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest(patient,List.of(charge.getId()),null,null,null,null,null,null,null));
        bills.issue(bill.id());
        assertThat(jdbc.queryForObject("select laboratory_order_item_id from patient_bill_items where patient_bill_id=?",UUID.class,bill.id())).isEqualTo(item);
        authenticate("HOSPITAL_OWNER",org,branch);var report=analytics.read(branch,now.minusSeconds(60),Instant.now().plusSeconds(1));
        @SuppressWarnings("unchecked") var summary=(Map<String,Object>)report.get("summary");assertThat((BigDecimal)summary.get("billed")).isEqualByComparingTo("100");
    }
}
