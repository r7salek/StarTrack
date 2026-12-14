export const OTHER_FUNDING_OPTION = 'Other (please specify)';
export const FUNDING_CATALOG_REVIEWED = '2026-09-28';

export const PROJECT_FUNDERS: readonly string[] = [
  'UKRI', 'Innovate UK', 'NIHR', 'Wellcome Trust', 'BHF', 'LifeArc', 'Eu-Horizon',
  OTHER_FUNDING_OPTION,
];

const SCHEMES: Readonly<Record<string, readonly string[]>> = {
  UKRI: [
    'MRC Proof of Concept (formerly DPFS)',
    'MRC Impact Acceleration Awards (formerly Gap Fund)',
    'MRC Impact Acceleration Accounts (formerly Confidence in Concept)',
    'MRC Experimental Medicine',
    'BBSRC Proof of Concept (formerly Follow-on Fund)',
    'EPSRC Impact Acceleration Accounts',
    'EPSRC Standard Research',
    'EPSRC New Investigator Award',
    'EPSRC New Horizons',
    'UKRI Translation Proof of Concept',
  ],
  'Innovate UK': ['Biomedical Catalyst', 'Knowledge Transfer Partnership'],
  NIHR: [
    'i4i Product Development Awards (PDA)', 'i4i Connect', 'i4i FAST',
    'Efficacy and Mechanism Evaluation (EME)', 'Health Technology Assessment (HTA)',
    'Research for Patient Benefit (RfPB)', 'Health and Social Care Delivery Research (HSDR)',
    'i4i Challenge (historical)',
  ],
  'Wellcome Trust': [
    'Developing Concept Fund (DCF, Cambridge internal, historical)',
    'Early-Career Awards', 'Career Development Awards', 'Discovery Awards',
  ],
  BHF: [
    'Translational Awards', 'Translational Pump Priming Awards', 'Project Grants',
    'Programme Grants', 'Clinical Study Grants',
  ],
  LifeArc: ['Philanthropic Fund (paused/historical)'],
  'Eu-Horizon': ['EIC Pathfinder', 'EIC Transition', 'EIC Accelerator'],
};

const UKRI_ALIASES = new Set(['UKRI', 'UKRI-MRC', 'UKRI-EPSRC', 'other UKRI']);

export function editableFunders(funders: readonly string[]): string[] {
  return [...new Set(funders.map(funder => UKRI_ALIASES.has(funder) ? 'UKRI' : funder))];
}

export function schemesFor(funders: readonly string[], existing?: string): string[] {
  const options = new Set<string>();
  for (const funder of editableFunders(funders)) {
    for (const scheme of SCHEMES[funder] ?? []) options.add(scheme);
  }
  if (existing?.trim() && existing !== OTHER_FUNDING_OPTION) options.add(existing);
  options.add(OTHER_FUNDING_OPTION);
  return [...options];
}

export interface LegacyFundingOverview {
  schemeOverview?: string | null;
  schemeOverviewOther?: string | null;
  fundingOverviewNIHR?: string | null;
  fundingOverviewNIHROther?: string | null;
  fundingOverviewUKRIMRC?: string | null;
  fundingOverviewUKRIMRCOther?: string | null;
  fundingOverviewWellcomeTrust?: string | null;
  fundingOverviewWellcomeTrustOther?: string | null;
}

export interface EditableScheme {
  schemeOverview: string;
  legacyDetails: readonly string[];
}

function legacyDetail(label: string, selected?: string | null, other?: string | null): string[] {
  const values = [selected, other].filter((value): value is string =>
    typeof value === 'string' && value.trim().length > 0 && value !== OTHER_FUNDING_OPTION);
  return values.length ? [`${label}: ${[...new Set(values)].join('; ')}`] : [];
}

export function editableScheme(row: LegacyFundingOverview): EditableScheme {
  const legacyDetails = [
    ...legacyDetail('NIHR', row.fundingOverviewNIHR, row.fundingOverviewNIHROther),
    ...legacyDetail('UKRI', row.fundingOverviewUKRIMRC, row.fundingOverviewUKRIMRCOther),
    ...legacyDetail('Wellcome Trust', row.fundingOverviewWellcomeTrust, row.fundingOverviewWellcomeTrustOther),
  ];
  return {
    schemeOverview: row.schemeOverview?.trim() ? row.schemeOverview : legacyDetails.join('; '),
    legacyDetails,
  };
}
