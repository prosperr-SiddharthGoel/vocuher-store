// Maps Prosperr FBP categories to the Hubble voucher store.
//
// hubbleCategory: value for the SDK deep link /search?category=<value>. Confirm the exact category keys
//   your client is configured with in the Hubble integration portal (or via Hubble's store search API)
//   and update them here; a wrong key opens an empty search.
// brands: optional quick picks. Add a brandId (e.g. "01GMAVS2CHXR0XP1BZSTA9A44K", from the portal or the
//   search API) to open that brand's purchase page directly via /buy/{brandId}; without one the
//   category search opens instead.
// hubbleCategory: null means no voucher entry for that category (Fuel is WIP, Telephone is out of scope).

export const FBP_CATEGORIES = [
  {
    key: 'food',
    title: 'Food & Meals',
    monthlyLimit: 2200,
    claimed: 1450,
    hubbleCategory: 'FOOD',
    voucherPitch: 'Save on Zomato and BigBasket with vouchers',
    brands: [
      { name: 'Zomato', brandId: null },
      { name: 'BigBasket', brandId: null },
    ],
  },
  {
    key: 'gadgets',
    title: 'Gadgets & Electronics',
    monthlyLimit: 5000,
    claimed: 0,
    hubbleCategory: 'ELECTRONICS',
    voucherPitch: 'Croma and Vijay Sales vouchers at a discount',
    brands: [
      { name: 'Croma', brandId: null },
      { name: 'Vijay Sales', brandId: null },
    ],
  },
  {
    key: 'travel',
    title: 'Leave Travel (LTA)',
    monthlyLimit: 10000,
    claimed: 3200,
    hubbleCategory: 'TRAVEL',
    voucherPitch: 'MakeMyTrip flight and hotel vouchers',
    brands: [
      { name: 'MakeMyTrip Flights', brandId: null },
      { name: 'MakeMyTrip Hotels', brandId: null },
    ],
  },
  {
    key: 'fuel',
    title: 'Fuel & Conveyance',
    monthlyLimit: 3000,
    claimed: 2100,
    hubbleCategory: null,
    voucherPitch: null,
    brands: [],
  },
  {
    key: 'telephone',
    title: 'Telephone & Internet',
    monthlyLimit: 1500,
    claimed: 999,
    hubbleCategory: null,
    voucherPitch: null,
    brands: [],
  },
];

export function findCategory(key) {
  return FBP_CATEGORIES.find((category) => category.key === key);
}

/** The SDK route + params to open for a category or one of its brands. */
export function storeTargetFor(category, brand) {
  if (brand?.brandId) {
    return { route: `/buy/${brand.brandId}`, params: undefined };
  }
  if (category?.hubbleCategory) {
    return { route: '/search', params: { category: category.hubbleCategory } };
  }
  return { route: '/', params: undefined };
}
