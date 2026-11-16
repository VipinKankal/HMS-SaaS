package com.hms.modules.hospitalurl.service;

import com.hms.common.exception.ConflictException;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.hospitalurl.dto.HospitalUrlUpdateRequest;
import com.hms.modules.auth.service.TenantUrlBuilder;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.entity.HospitalUrlHistory;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.hospitalurl.repository.HospitalUrlHistoryRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class HospitalUrlService {

    private final HospitalUrlRepository urlRepository;
    private final HospitalUrlHistoryRepository historyRepository;
    private final AuthorizationService authorization;
    private final AuditService audit;
    private final BranchRepository branches;
    private final TenantUrlBuilder tenantUrls;
    private final OrganizationRepository organizations;

    public HospitalUrlService(HospitalUrlRepository urlRepository,
                              HospitalUrlHistoryRepository historyRepository,
                              AuthorizationService authorization, AuditService audit, BranchRepository branches,
                              TenantUrlBuilder tenantUrls, OrganizationRepository organizations) {
        this.urlRepository = urlRepository;
        this.historyRepository = historyRepository;
        this.authorization = authorization;
        this.audit = audit;
        this.branches = branches;
        this.tenantUrls = tenantUrls;
        this.organizations = organizations;
    }

    @Transactional
    public HospitalUrl reserveUrl(UUID organizationId, String urlSlug, String fullUrl) {
        authorization.requireRole("SUPER_ADMIN");
        var organization = organizations.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Hospital not found"));
        if (!java.util.Objects.equals(organization.getSlug(), urlSlug)) {
            throw new ConflictException("URL_SLUG_MISMATCH", "URL slug must match the hospital's assigned slug");
        }
        String canonicalUrl = tenantUrls.loginUrl(urlSlug);
        if (urlRepository.existsByUrlSlug(urlSlug)) {
            throw new ConflictException("URL_SLUG_ALREADY_EXISTS", "This URL slug is already reserved");
        }
        if (urlRepository.existsByOrganizationId(organizationId)) {
            throw new ConflictException("HOSPITAL_URL_ALLOWED_ONCE", "A hospital URL is already reserved for this organization");
        }
        HospitalUrl url = new HospitalUrl();
        url.setOrganizationId(organizationId);
        url.setUrlSlug(urlSlug);
        url.setFullUrl(canonicalUrl);
        url.setStatus(HospitalUrl.STATUS_RESERVED);
        url.setReservedAt(Instant.now());
        HospitalUrl saved = urlRepository.save(url);
        recordHistory(saved, "RESERVE", null, HospitalUrl.STATUS_RESERVED, authorization.currentUserId());
        return saved;
    }

    @Transactional
    public HospitalUrl activateUrl(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        UUID actorId = authorization.currentUserId();
        HospitalUrl url = urlRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSPITAL_URL_NOT_FOUND", "No URL reserved for this hospital"));
        if (!HospitalUrl.STATUS_RESERVED.equals(url.getStatus())) {
            throw new ConflictException("URL_NOT_RESERVED", "URL must be in RESERVED state to activate");
        }
        String oldStatus = url.getStatus();
        requireMainBranchSetup(organizationId);
        url.setStatus(HospitalUrl.STATUS_ACTIVE);
        url.setActivatedAt(Instant.now());
        HospitalUrl saved = urlRepository.save(url);
        recordHistory(saved, "ACTIVATE", oldStatus, HospitalUrl.STATUS_ACTIVE, actorId);
        return saved;
    }

    @Transactional
    public HospitalUrl lockUrl(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        UUID actorId = authorization.currentUserId();
        HospitalUrl url = urlRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSPITAL_URL_NOT_FOUND", "No URL reserved for this hospital"));
        if (HospitalUrl.STATUS_LOCKED.equals(url.getStatus())) {
            throw new ConflictException("URL_ALREADY_LOCKED", "URL is already locked");
        }
        String oldStatus = url.getStatus();
        url.setStatus(HospitalUrl.STATUS_LOCKED);
        url.setLockedAt(Instant.now());
        url.setLockedBy(actorId);
        HospitalUrl saved = urlRepository.save(url);
        recordHistory(saved, "LOCK", oldStatus, HospitalUrl.STATUS_LOCKED, actorId);
        return saved;
    }

    @Transactional
    public HospitalUrl unlockUrl(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        UUID actorId = authorization.currentUserId();
        HospitalUrl url = urlRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSPITAL_URL_NOT_FOUND", "No URL reserved for this hospital"));
        if (!HospitalUrl.STATUS_LOCKED.equals(url.getStatus())) {
            throw new ConflictException("URL_NOT_LOCKED", "URL must be in LOCKED state to unlock");
        }
        String oldStatus = url.getStatus();
        requireMainBranchSetup(organizationId);
        url.setStatus(HospitalUrl.STATUS_ACTIVE);
        url.setUnlockedAt(Instant.now());
        url.setLockedBy(null);
        HospitalUrl saved = urlRepository.save(url);
        recordHistory(saved, "UNLOCK", oldStatus, HospitalUrl.STATUS_ACTIVE, actorId);
        return saved;
    }

    @Transactional
    public HospitalUrl updateUrl(UUID organizationId, HospitalUrlUpdateRequest request) {
        authorization.requireRole("SUPER_ADMIN");
        HospitalUrl url = urlRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSPITAL_URL_NOT_FOUND", "No URL reserved for this hospital"));
        if (!url.getUrlSlug().equals(request.expectedUrlSlug())) {
            throw new ConflictException("URL_SLUG_STALE", "Hospital URL changed. Reload before editing.");
        }
        // Audit snapshots do not reserve slugs against concurrent organization creation.
        throw new ConflictException("URL_RENAME_BLOCKED",
                "URL editing is unavailable until retired slugs can be reserved reliably. No changes were made.");
    }

    private void requireMainBranchSetup(UUID organizationId) {
        var mainBranches = branches.findByOrganizationIdOrderByNameAsc(organizationId).stream()
                .filter(Branch::isMainBranch).toList();
        if (mainBranches.size() != 1 || !Branch.SETUP_COMPLETED.equals(mainBranches.getFirst().getSetupStatus())) {
            throw new ConflictException("MAIN_BRANCH_SETUP_REQUIRED",
                    "Exactly one Main Branch with completed setup is required to activate or unlock the hospital URL.");
        }
    }

    public HospitalUrl getUrlByOrganization(UUID organizationId) {
        authorization.requireRole("SUPER_ADMIN");
        return urlRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HOSPITAL_URL_NOT_FOUND", "No URL reserved for this hospital"));
    }

    public List<HospitalUrlHistory> getUrlHistory(UUID urlId) {
        authorization.requireRole("SUPER_ADMIN");
        return historyRepository.findByHospitalUrlIdOrderByCreatedAtDesc(urlId);
    }

    private void recordHistory(HospitalUrl url, String action, String oldStatus, String newStatus, UUID actorId) {
        HospitalUrlHistory history = new HospitalUrlHistory();
        history.setHospitalUrlId(url.getId());
        history.setAction(action);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setActorId(actorId);
        history.setActorRole("SUPER_ADMIN");
        historyRepository.save(history);
    }
}
