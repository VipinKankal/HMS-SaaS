package com.hms.modules.pricing.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.radiology.service.RadiologyBillingService;
import com.hms.security.AuthenticatedUser;
import com.hms.testing.PostgresTestDatabase;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=validate","logging.level.root=WARN","debug=false","hms.bootstrap.super-admin.enabled=false"})
@EnabledIf("databaseAvailable")
class RadiologyBillingIntegrationTest {
    static boolean databaseAvailable() {return PostgresTestDatabase.available();}
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {PostgresTestDatabase.configure(registry);}
    @Autowired JdbcTemplate jdbc;
    @Autowired RadiologyPricing pricing;
    @Autowired RadiologyBillingService billing;
    @Autowired PatientBillService bills;
    UUID org,branch,user,patient,procedure,order;
    @BeforeEach void fixture() {
        UUID company=UUID.randomUUID();org=UUID.randomUUID();branch=UUID.randomUUID();user=UUID.randomUUID();patient=UUID.randomUUID();procedure=UUID.randomUUID();order=UUID.randomUUID();
        jdbc.update("insert into companies(id,name,code,email,timezone,currency_code,status,created_at,updated_at) values(?,'Imaging invoice test',?,?,'Asia/Kolkata','INR','ACTIVE',now(),now())",company,company.toString(),company+"@test.invalid");
        jdbc.update("insert into organizations(id,company_id,name,code,email,timezone,currency_code,status,created_at,updated_at) values(?,?,'Hospital',?,?,'Asia/Kolkata','INR','ACTIVE',now(),now())",org,company,org.toString(),org+"@test.invalid");
        jdbc.update("insert into branches(id,organization_id,name,code,timezone,status,created_at,updated_at) values(?,?,'Branch',?,'Asia/Kolkata','ACTIVE',now(),now())",branch,org,branch.toString());
        jdbc.update("insert into users(id,organization_id,first_name,last_name,email,status,created_at,updated_at) values(?,?,'Imaging','Billing',?,'ACTIVE',now(),now())",user,org,user+"@test.invalid");
        jdbc.update("insert into patients(id,organization_id,uhid,first_name,last_name,status,created_at,updated_at) values(?,?,?,'Patient','Imaging','ACTIVE',now(),now())",patient,org,patient.toString());
        jdbc.update("insert into radiology_procedures(id,organization_id,name,code,status) values(?,?,'Chest X-Ray',?,'ACTIVE')",procedure,org,procedure.toString());
        jdbc.update("insert into radiology_orders(id,organization_id,branch_id,patient_id,procedure_id,status,ordered_at) values(?,?,?,?,?,'ORDERED',now())",order,org,branch,patient,procedure);
        login("HOSPITAL_OWNER");publish("INITIAL","1000",Instant.now().minusSeconds(5),null);
    }
    @AfterEach void clear() {SecurityContextHolder.clearContext();}
    void login(String role) {
        var principal=new AuthenticatedUser(user,null,org,branch,Set.of(role),Set.of("PATIENT_CHARGE_CREATE","PATIENT_BILL_CREATE","PATIENT_BILL_VIEW"),0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,List.of()));
    }
    void publish(String mode,String price,Instant at,UUID base) {
        var preview=pricing.preview(new RadiologyPricing.Batch(mode,"EXACT",List.of(new RadiologyPricing.Row(procedure,null,new BigDecimal(price),at,"Approved invoice test",base))));
        assertThat(preview.valid()).as(preview.rows().toString()).isTrue();pricing.publish(preview.operationId());
    }
    @Test void issuedInvoicePreservesItsSnapshotAfterRevision() {
        var base=pricing.resolve(org,procedure,branch,Instant.now());login("RECEPTIONIST");
        var charge=billing.charge(order);assertThat(billing.charge(order).get("id")).isEqualTo(charge.get("id"));
        var invoice=bills.create(new PatientBillCreateRequest(patient,List.of((UUID)charge.get("id")),null,null,null,null,null,null,null));
        bills.issue(invoice.id());login("HOSPITAL_OWNER");publish("REVISION","1500",Instant.now(),base.versionId());
        var historical=bills.get(invoice.id());assertThat(historical.grandTotal()).isEqualByComparingTo("1000");
        assertThat(historical.items()).singleElement().satisfies(item->{assertThat(item.unitPrice()).isEqualByComparingTo("1000");assertThat(item.serviceNameSnapshot()).isEqualTo("Chest X-Ray");});
        assertThat(pricing.resolve(org,procedure,branch,Instant.now()).price()).isEqualByComparingTo("1500");
    }
    @Test void receptionistCannotApplyUnapprovedImagingDiscount() {
        login("RECEPTIONIST");var charge=billing.charge(order);
        assertThatThrownBy(()->bills.create(new PatientBillCreateRequest(patient,List.of((UUID)charge.get("id")),null,null,"FIXED","Unapproved",null,BigDecimal.ONE,null)))
            .isInstanceOf(BusinessValidationException.class).hasMessageContaining("approved policy");
    }
}
