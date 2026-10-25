package com.hms.modules.ipd.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;

/** Technical bill identities do not carry editable default tariffs. */
@Service
public class IpdBillingIdentities {
    private final JdbcTemplate jdbc;
    public IpdBillingIdentities(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public UUID require(UUID org,UUID branch,String kind) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,"ipd-service:"+org+":"+branch+":"+kind);
        var ids=jdbc.query("select id from service_masters where organization_id=? and branch_id=? and code=? and service_type='IPD_LOCKED' order by id",(rs,n)->rs.getObject(1,UUID.class),org,branch,"IPD_"+kind);
        if(!ids.isEmpty()) return ids.getFirst();
        UUID id=UUID.randomUUID();
        jdbc.update("insert into service_masters(id,organization_id,branch_id,code,name,service_type,status,created_at,updated_at) values(?,?,?,?,?,'IPD_LOCKED','ACTIVE',now(),now())",id,org,branch,"IPD_"+kind,"IPD "+kind.toLowerCase(Locale.ROOT));
        return id;
    }
    public void prepare(UUID org,UUID scope) {
        var branches=jdbc.query("select id from branches where organization_id=? and (?::uuid is null or id=?) order by id",(rs,n)->rs.getObject(1,UUID.class),org,scope,scope);
        for(var branch:branches) for(var kind:List.of("ADMISSION","ACCOMMODATION","PACKAGE")) require(org,branch,kind);
    }
}
