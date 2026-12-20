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
    @Autowired com.hms.modules.laboratory.service.LabPackagePricingService packagePricing;
    @Autowired com.hms.modules.laboratory.service.LabDiscountService discounts;
    @Autowired com.hms.modules.laboratory.service.LabTaxRuleService taxes;
    @Autowired LaboratoryPricingNotifications notifications;
    UUID org,branch,user,test,patient;
    @BeforeEach void fixture(){
        org=UUID.randomUUID();branch=UUID.randomUUID();user=UUID.randomUUID();test=UUID.randomUUID();patient=UUID.randomUUID();
        jdbc.update("insert into organizations(id,name,code,slug,email,timezone,currency_code,status,created_at,updated_at) values(?, 'Hospital', ?, ?, ?,'Asia/Kolkata','INR','ACTIVE',now(),now())",org,org.toString(),org.toString().replace("-",""),org+"@test.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",branch,org,branch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Lab','Owner',?,'ACTIVE','ACTIVE',now(),now())",user,org,user+"@test.invalid");
        jdbc.update("insert into patients(id,organization_id,branch_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,?,'Lab','Patient','ACTIVE',now(),now())",patient,org,branch,patient.toString());
        jdbc.update("insert into lab_test_masters(id,organization_id,name,code,status,created_at,updated_at) values(?,?,'CBC',?,'ACTIVE',now(),now())",test,org,test.toString());
        authenticate("HOSPITAL_OWNER",org,branch);
    }
    void authenticate(String role,UUID tenant,UUID scope){
        var principal=new AuthenticatedUser(user,tenant,scope,Set.of(role),Set.of("PATIENT_BILL_CREATE","PATIENT_BILL_VIEW","PATIENT_BILL_ISSUE"),0);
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
    @Test void deactivatedCatalogCannotBePublishedFromAnOldPreview(){
        var preview=pricing.preview(List.of(row(null,"100",Instant.now(),null)));
        jdbc.update("update lab_test_masters set status='INACTIVE' where id=?",test);
        assertThatThrownBy(()->pricing.publish(preview.operationId())).hasMessageContaining("active catalog");
        assertThat(pricing.history(test,null)).isEmpty();
    }
    UUID packageFixture(){
        UUID pack=UUID.randomUUID(),composition=UUID.randomUUID();
        jdbc.update("insert into lab_packages(id,organization_id,code,name,created_by) values(?,?,?,'CBC package',?)",pack,org,pack.toString(),user);
        jdbc.update("insert into lab_package_composition_versions(id,package_id,version_number,created_by) values(?,?,1,?)",composition,pack,user);
        jdbc.update("insert into lab_package_composition_items(composition_version_id,test_id,test_code_snapshot,test_name_snapshot) values(?,?,'CBC','CBC')",composition,test);
        return pack;
    }
    com.hms.modules.laboratory.dto.request.LabPackagePriceRequest packageRow(UUID pack,String amount){
        return new com.hms.modules.laboratory.dto.request.LabPackagePriceRequest(pack,1,null,new BigDecimal(amount),null,null,Instant.now().minusSeconds(1),"Approved package price");
    }
    @Test void packagePreviewPublishesImmutablyAndRejectsCompetingPreview(){
        UUID pack=packageFixture();
        assertThat(packagePricing.definitions(null,null).getFirst().get("current_price")).isNull();
        var first=packagePricing.preview(packageRow(pack,"150"));
        var second=packagePricing.preview(packageRow(pack,"160"));
        assertThat(first.includedTests()).hasSize(1);
        assertThat(packagePricing.history(pack,1,null)).isEmpty();
        var price=packagePricing.publishPreview(first.operationId());
        assertThat(packagePricing.publishPreview(first.operationId()).id()).isEqualTo(price.id());
        assertThatThrownBy(()->packagePricing.publishPreview(second.operationId())).hasMessageContaining("changed");
        assertThatThrownBy(()->jdbc.update("update lab_package_prices set package_price=1 where id=?",price.id())).hasMessageContaining("immutable");
    }
    @Test void packageCompositionMustStillMatchAtPublication(){
        UUID pack=packageFixture();var preview=packagePricing.preview(packageRow(pack,"150"));
        jdbc.update("update lab_packages set current_composition_version=2 where id=?",pack);
        assertThatThrownBy(()->packagePricing.publishPreview(preview.operationId())).hasMessageContaining("current package composition");
        assertThat(packagePricing.history(pack,1,null)).isEmpty();
    }
    @Test void draftPoliciesAreScopedAndCannotBeActivated(){
        var draft=discounts.create(new com.hms.modules.laboratory.service.LabDiscountService.DiscountCreateRequest("Draft","PERCENTAGE",BigDecimal.TEN,"TEST",test,branch,Instant.now(),null,"Pending policy"));
        assertThat(draft.status()).isEqualTo("DRAFT");
        assertThatThrownBy(()->discounts.activate(draft.id())).hasMessageContaining("policy");
        assertThatThrownBy(()->discounts.create(new com.hms.modules.laboratory.service.LabDiscountService.DiscountCreateRequest("Draft","FIXED",BigDecimal.ONE,"TEST",UUID.randomUUID(),branch,Instant.now(),null,"Pending policy"))).hasMessageContaining("hospital");
        assertThatThrownBy(()->taxes.create(new com.hms.modules.laboratory.service.LabTaxRuleService.TaxRuleCreateRequest("Draft","Lab",BigDecimal.ZERO,Instant.now(),UUID.randomUUID(),null))).hasMessageContaining("hospital");
    }
    @Test void committedNotificationsAreDeduplicated(){
        UUID role=UUID.randomUUID(),otherBranch=UUID.randomUUID(),otherUser=UUID.randomUUID();
        jdbc.update("insert into roles(id,organization_id,code,name,scope_type,system_role,status,created_at,updated_at) values(?,?,'RECEPTIONIST','Receptionist','BRANCH',false,'ACTIVE',now(),now())",role,org);
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Other branch',?,'Asia/Kolkata','ACTIVE',now(),now())",otherBranch,org,otherBranch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,account_status,status,created_at,updated_at) values(?,?,'Other','Staff',?,'ACTIVE','ACTIVE',now(),now())",otherUser,org,otherUser+"@test.invalid");
        for(UUID recipient:List.of(user,otherUser)){
            UUID assigned=recipient.equals(user)?branch:otherBranch;
            jdbc.update("insert into user_roles(id,user_id,role_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),recipient,role,org,assigned,user);
            jdbc.update("insert into user_branches(id,user_id,organization_id,branch_id,status,assigned_at,assigned_by) values(?,?,?,?,'ACTIVE',now(),?)",UUID.randomUUID(),recipient,org,assigned,user);
        }
        var preview=pricing.preview(List.of(row(branch,"100",Instant.now().minusSeconds(1),null)));pricing.publish(preview.operationId());
        UUID pack=packageFixture();var packagePreview=packagePricing.preview(new com.hms.modules.laboratory.dto.request.LabPackagePriceRequest(pack,1,branch,new BigDecimal("150"),null,null,Instant.now().minusSeconds(1),"Scoped package price"));packagePricing.publishPreview(packagePreview.operationId());
        notifications.reconcile();notifications.reconcile();
        assertThat(jdbc.queryForObject("select count(*) from laboratory_pricing_events where event_key=?",Integer.class,"published:"+preview.operationId()+":"+branch)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from laboratory_pricing_events where event_key=?",Integer.class,"published:"+packagePreview.operationId()+":"+branch)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id=? and user_id=? and event_type='LABORATORY_PRICING_CHANGED'",Integer.class,org,user)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from notifications where organization_id=? and user_id=? and event_type='LABORATORY_PRICING_CHANGED'",Integer.class,org,otherUser)).isZero();
    }
    @Test void chargeAndInvoiceRetainOrderSnapshotAndAnalyticsReadRealRows(){
        Instant now=Instant.now();publish(row(null,"100",now.minusSeconds(10),null));
        var base=pricing.resolve(org,test,branch,now);UUID order=UUID.randomUUID(),item=UUID.randomUUID();
        jdbc.update("insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,order_number,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'ORDERED',now(),now(),now())",order,org,branch,patient,user,order.toString());
        jdbc.update("insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,test_code_snapshot,price_snapshot,pricing_version_id,status,created_at,updated_at) values(?,?,?,'CBC','CBC',100,?,'ORDERED',now(),now())",item,order,test,base.versionId());
        publish(row(null,"200",now.minusSeconds(1),base.versionId()));
        authenticate("RECEPTIONIST",org,branch);var charge=billing.createCharge(item);
        assertThat(billing.createCharge(item).getId()).isEqualTo(charge.getId());assertThat(charge.getUnitPrice()).isEqualByComparingTo("100");
        UUID billId=jdbc.queryForObject(
                "select patient_bill_id from patient_bill_items where patient_charge_id=?",UUID.class,charge.getId());
        var bill=bills.get(billId);
        assertThat(bill.status()).isEqualTo("ISSUED");
        assertThat(jdbc.queryForObject("select laboratory_order_item_id from patient_bill_items where patient_bill_id=?",UUID.class,bill.id())).isEqualTo(item);
        authenticate("HOSPITAL_OWNER",org,branch);var report=analytics.read(branch,now.minusSeconds(60),Instant.now().plusSeconds(1));
        @SuppressWarnings("unchecked") var summary=(Map<String,Object>)report.get("summary");assertThat((BigDecimal)summary.get("billed")).isEqualByComparingTo("100");
    }
    @Test void missingPriceDoesNotCreateChargeAndResolutionIssuesInvoiceWithoutCollecting(){
        UUID order=UUID.randomUUID(),item=UUID.randomUUID();
        jdbc.update("insert into lab_orders(id,organization_id,branch_id,patient_id,ordered_by,order_number,status,ordered_at,created_at,updated_at) values(?,?,?,?,?,?,'ORDERED',now(),now(),now())",order,org,branch,patient,user,order.toString());
        jdbc.update("insert into lab_order_items(id,lab_order_id,lab_test_master_id,test_name_snapshot,test_code_snapshot,status,created_at,updated_at) values(?,?,?,'CBC','CBC','PENDING',now(),now())",item,order,test);
        authenticate("LABORATORY_STAFF",org,branch);
        assertThat(billing.billOrderAfterCreation(order)).isNull();
        assertThat(jdbc.queryForObject("select count(*) from patient_charges where laboratory_order_item_id=?",Integer.class,item)).isZero();

        authenticate("HOSPITAL_OWNER",org,branch);
        publish(row(null,"100",Instant.now().minusSeconds(1),null));
        authenticate("RECEPTIONIST",org,branch);
        var charge=billing.createCharge(item);
        assertThat(charge.getUnitPrice()).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("select count(*) from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id where i.patient_charge_id=? and b.status='ISSUED'",Integer.class,charge.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from patient_payments p join patient_bill_items i on i.patient_bill_id=p.patient_bill_id where i.patient_charge_id=?",Integer.class,charge.getId())).isZero();
    }
}
