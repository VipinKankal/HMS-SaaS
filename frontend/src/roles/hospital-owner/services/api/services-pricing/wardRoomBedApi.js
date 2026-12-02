import { apiRequest } from './apiClient';

const BASE_PATH = '/api/v1/owner/ipd-pricing';
const CATALOG_KINDS = ['IPD_WARD', 'IPD_ROOM', 'IPD_BED'];
const PAGE_SIZE = 100;

function responseData(response) {
  if (response?.success === false) {
    throw new Error(response.message || 'The pricing request failed.');
  }
  return response?.data ?? response;
}

function mapCatalogItem(item) {
  const inventoryStatus = String(item.inventory_status || '').toUpperCase();
  const applicablePriceKind = item.applicable_price_kind ?? null;
  const applicableCategoryPricing = item.applicable_category_pricing === true;
  const categoryPricing =
    applicableCategoryPricing && applicablePriceKind === item.kind;
  const canBePriced = ['ACTIVE', 'AVAILABLE', 'OCCUPIED', 'CLEANING', 'MAINTENANCE'].includes(
    inventoryStatus
  );
  const price =
    item.applicable_price == null
      ? item.current_price == null
        ? null
        : Number(item.current_price)
      : Number(item.applicable_price);
  const applicablePriceVersionId =
    item.applicable_price_version_id ?? item.current_version_id ?? null;
  const hasPublishedPrice = price != null && applicablePriceVersionId != null;
  const applicableSource =
    applicablePriceKind === 'IPD_ROOM' ? 'Room' : applicablePriceKind === 'IPD_WARD' ? 'Ward' : 'Bed';
  const categoryKey =
    item.kind === 'IPD_BED'
      ? item.bed_category_key ?? null
      : item.kind === 'IPD_ROOM'
        ? item.room_category_key ?? null
        : null;
  const roomCategory =
    item.kind === 'IPD_BED' && categoryKey
      ? categoryKey.split(':').at(-2)
      : item.kind === 'IPD_ROOM' && categoryKey
        ? categoryKey.split(':').at(-1)
        : null;
  const unit =
    item.kind === 'IPD_WARD'
      ? hasPublishedPrice
        ? 'Ward fallback per day'
        : 'Location / category'
      : item.kind === 'IPD_ROOM'
        ? 'Room per day'
        : applicablePriceKind === 'IPD_ROOM'
          ? 'Room per day'
          : applicablePriceKind === 'IPD_WARD'
            ? 'Ward fallback per day'
            : 'Bed per day';
  const historyTargets =
    item.kind === 'IPD_BED' &&
    hasPublishedPrice &&
    ['IPD_ROOM', 'IPD_WARD'].includes(applicablePriceKind)
      ? [
          {
            kind: applicablePriceKind,
            serviceId: applicablePriceKind === 'IPD_WARD' ? item.ward_id : item.room_id,
            sourceName: applicablePriceKind === 'IPD_WARD' ? item.ward_name : item.room_number,
            currentVersionId: applicablePriceVersionId,
            categoryPricing: applicableCategoryPricing,
          },
        ]
      : [];
  const pricingRuleLabel =
    item.kind === 'IPD_WARD' && hasPublishedPrice
      ? 'Fallback only · not additive'
      : item.kind === 'IPD_BED' && hasPublishedPrice && applicablePriceKind !== 'IPD_BED'
        ? `Covered by ${applicableSource}${applicableCategoryPricing ? ' category' : ''} rule`
        : categoryPricing
          ? `Shared ${item.category} ${item.kind === 'IPD_BED' ? 'Bed' : 'Room'} rule`
          : hasPublishedPrice
            ? `${applicableSource}-specific rule`
            : null;

  return {
    id: item.service_id,
    serviceId: item.service_id,
    kind: item.kind,
    branchId: item.branch_id ?? null,
    wardId: item.ward_id ?? null,
    roomId: item.room_id ?? null,
    wardName: item.ward_name ?? null,
    roomNumber: item.room_number ?? null,
    roomCategory,
    name: item.name,
    code: item.code,
    category: item.category || item.kind.replace('IPD_', ''),
    unit,
    price,
    currencyCode: item.currency_code || 'INR',
    status: !canBePriced
      ? 'Inactive'
      : hasPublishedPrice
        ? 'Priced'
        : 'Unpriced',
    pricingReadiness:
      item.kind === 'IPD_BED'
        ? hasPublishedPrice
          ? 'PRICE_READY'
          : 'PRICE_PENDING'
        : null,
    setupStatus: item.setup_status ?? 'SETUP_COMPLETED',
    operationalStatus: inventoryStatus,
    version: item.version_number == null ? null : `V${item.version_number}`,
    currentVersionId: applicablePriceVersionId,
    baseVersionId: item.base_version_id ?? null,
    categoryBaseVersionId: item.category_base_version_id ?? null,
    categoryKey:
      item.kind === 'IPD_BED'
        ? item.bed_category_key ?? null
        : item.kind === 'IPD_ROOM'
          ? item.room_category_key ?? null
          : null,
    categoryPricing,
    applicablePriceVersionId,
    definitionVersionId: item.definition_version_id ?? null,
    scheduledPrice: item.scheduled_price == null ? null : Number(item.scheduled_price),
    scheduledFrom: item.scheduled_from ?? null,
    inventoryStatus,
    applicablePrice: item.applicable_price == null ? null : Number(item.applicable_price),
    applicablePriceKind,
    applicableCategoryPricing,
    historyTargets,
    pricingRuleLabel,
    priceLabel:
      item.kind === 'IPD_BED' &&
      hasPublishedPrice &&
      applicablePriceKind !== 'IPD_BED'
        ? `Covered by ${applicableSource} pricing`
        : null,
    details:
      item.scheduled_price != null && item.scheduled_from
        ? `Next price ${item.currency_code || 'INR'} ${item.scheduled_price} from ${new Date(item.scheduled_from).toLocaleString('en-IN')}`
        : item.kind === 'IPD_WARD' && hasPublishedPrice
          ? 'Fallback only; not added to Room or Bed tariffs.'
          : categoryPricing && item.kind === 'IPD_BED'
            ? `This rule applies to matching ${item.category} Beds in ${item.ward_name || 'this Ward'}.`
            : categoryPricing && item.kind === 'IPD_ROOM'
              ? `This rule applies to matching ${item.category} Rooms in ${item.ward_name || 'this Ward'}.`
              : item.kind === 'IPD_BED' &&
                  hasPublishedPrice &&
                  applicablePriceKind !== 'IPD_BED'
                ? `Covered by ${applicableSource} pricing.`
                : '',
  };
}

async function getCatalogPage(kind, branchId, page) {
  const query = new URLSearchParams({
    kind,
    branchId,
    page: String(page),
    size: String(PAGE_SIZE),
  });
  const response = responseData(await apiRequest(`${BASE_PATH}/catalog?${query}`));
  if (!Array.isArray(response?.items) || !Number.isInteger(response.totalElements)) {
    throw new Error('The IPD pricing catalog response was incomplete.');
  }
  return response;
}

async function getAllCatalogItems(kind, branchId) {
  const firstPage = await getCatalogPage(kind, branchId, 0);
  const items = [...firstPage.items];
  const pageCount = Math.ceil(firstPage.totalElements / PAGE_SIZE);

  for (let page = 1; page < pageCount; page += 1) {
    const result = await getCatalogPage(kind, branchId, page);
    items.push(...result.items);
  }

  if (items.length < firstPage.totalElements) {
    throw new Error('The IPD pricing catalog could not be fully loaded.');
  }
  return items;
}

export const wardRoomBedApi = {
  async branches() {
    const branches = responseData(await apiRequest(`${BASE_PATH}/branches`));
    if (!Array.isArray(branches)) {
      throw new Error('The branch list response was invalid.');
    }
    return branches.map((branch) => ({ id: String(branch.id), name: branch.name }));
  },

  async list(branchId) {
    if (!branchId) throw new Error('Select a branch to load its pricing catalog.');
    const groups = await Promise.all(
      CATALOG_KINDS.map((kind) => getAllCatalogItems(kind, branchId))
    );
    const records = groups.flat().map(mapCatalogItem);
    const countsByWard = new Map();
    const bedsByRoom = new Map();

    records.forEach((record) => {
      if (!record.wardId || !['IPD_ROOM', 'IPD_BED'].includes(record.kind)) return;

      const counts = countsByWard.get(record.wardId) || { rooms: 0, beds: 0 };
      if (record.kind === 'IPD_ROOM') counts.rooms += 1;
      if (record.kind === 'IPD_BED') {
        counts.beds += 1;
        if (record.roomId) bedsByRoom.set(record.roomId, (bedsByRoom.get(record.roomId) || 0) + 1);
      }
      countsByWard.set(record.wardId, counts);
    });

    return records.map((record) => {
      if (record.kind === 'IPD_WARD') {
        return {
          ...record,
          roomCount: countsByWard.get(record.serviceId)?.rooms ?? 0,
          bedCount: countsByWard.get(record.serviceId)?.beds ?? 0,
        };
      }
      if (record.kind === 'IPD_ROOM') {
        return { ...record, bedCount: bedsByRoom.get(record.serviceId) ?? 0 };
      }
      return record;
    });
  },

  async history(branchId, record) {
    const targets = record.historyTargets?.length ? record.historyTargets : [record];
    const histories = await Promise.all(
      targets.map(async (target) => {
        const query = new URLSearchParams({
          kind: target.kind,
          serviceId: target.serviceId,
          branchId,
          categoryPricing: String(Boolean(target.categoryPricing)),
        });
        const response = responseData(await apiRequest(`${BASE_PATH}/history?${query}`));
        if (!Array.isArray(response?.items)) {
          throw new Error('The price history response was invalid.');
        }
        return response.items.map((item) => ({
          ...item,
          sourceName: target.sourceName || null,
        }));
      })
    );
    return histories.flat().sort(
      (left, right) => new Date(right.effective_from) - new Date(left.effective_from)
    );
  },

  async preview(batch) {
    const response = responseData(
      await apiRequest(`${BASE_PATH}/revisions/preview`, {
        method: 'POST',
        body: JSON.stringify(batch),
      })
    );
    if (!response?.valid) {
      const errors = response?.rows?.flatMap((row) => row.errors || []) || [];
      throw new Error(errors.join(' ') || 'The price preview was rejected.');
    }
    if (!response.operationId) {
      throw new Error('The price preview did not return an operation ID.');
    }
    return response;
  },

  async publish(operationId) {
    const response = responseData(
      await apiRequest(`${BASE_PATH}/publish`, {
        method: 'POST',
        body: JSON.stringify({ operationId }),
      })
    );
    if (!response?.published) {
      throw new Error('The backend did not confirm the price publication.');
    }
    return response;
  },
};
