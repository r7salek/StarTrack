import { editableFunders, editableScheme, OTHER_FUNDING_OPTION, PROJECT_FUNDERS, schemesFor } from './project-funding-options';

describe('Project funding options', () => {
  it('offers one UKRI funder and retains the existing Innovate UK convention', () => {
    expect(PROJECT_FUNDERS.filter(value => value.includes('UKRI'))).toEqual(['UKRI']);
    expect(PROJECT_FUNDERS).toContain('Innovate UK');
  });

  it('normalises aliases in a new editable array without changing the stored list', () => {
    const original = ['UKRI-MRC', 'UKRI-EPSRC', 'other UKRI', 'NIHR'];
    expect(editableFunders(original)).toEqual(['UKRI', 'NIHR']);
    expect(original).toEqual(['UKRI-MRC', 'UKRI-EPSRC', 'other UKRI', 'NIHR']);
  });

  it('combines funder schemes and retains an unrecognised historical selection verbatim', () => {
    const options = schemesFor(['UKRI-MRC', 'NIHR'], 'MRC - DPGF');
    expect(options).toContain('MRC Proof of Concept (formerly DPFS)');
    expect(options).toContain('BBSRC Proof of Concept (formerly Follow-on Fund)');
    expect(options).toContain('i4i Connect');
    expect(options).toContain('MRC - DPGF');
    expect(options).not.toContain('Discovery Awards');
    expect(options.filter(value => value === OTHER_FUNDING_OPTION).length).toBe(1);
  });

  it('always permits an explicitly named other scheme', () => {
    expect(schemesFor([])).toEqual([OTHER_FUNDING_OPTION]);
    expect(schemesFor(['An old funder'], 'An old scheme')).toEqual(['An old scheme', OTHER_FUNDING_OPTION]);
  });

  it('does not confuse institutional accounts with the former Gap Fund awards', () => {
    expect(schemesFor(['UKRI'])).toContain('MRC Impact Acceleration Accounts (formerly Confidence in Concept)');
    expect(schemesFor(['UKRI'])).toContain('MRC Impact Acceleration Awards (formerly Gap Fund)');
  });

  it('retains all legacy funder details when deriving a missing aggregate scheme', () => {
    const row = {
      fundingOverviewNIHR: 'i4i PDA', fundingOverviewUKRIMRC: 'DPFS',
      fundingOverviewWellcomeTrust: OTHER_FUNDING_OPTION,
      fundingOverviewWellcomeTrustOther: 'Local award',
    };
    expect(editableScheme(row)).toEqual({
      schemeOverview: 'NIHR: i4i PDA; UKRI: DPFS; Wellcome Trust: Local award',
      legacyDetails: ['NIHR: i4i PDA', 'UKRI: DPFS', 'Wellcome Trust: Local award'],
    });
    expect(row.fundingOverviewNIHR).toBe('i4i PDA');
  });

  it('never replaces an existing aggregate scheme or hides additional legacy details', () => {
    expect(editableScheme({ schemeOverview: 'WT-DCF', fundingOverviewNIHR: 'i4i Conenct' })).toEqual({
      schemeOverview: 'WT-DCF', legacyDetails: ['NIHR: i4i Conenct'],
    });
  });

  it('keeps Other selected and does not overwrite its separate free text', () => {
    const row = { schemeOverview: OTHER_FUNDING_OPTION, schemeOverviewOther: 'Bespoke scheme' };
    expect(editableScheme(row).schemeOverview).toBe(OTHER_FUNDING_OPTION);
    expect(row.schemeOverviewOther).toBe('Bespoke scheme');
    expect(editableScheme({})).toEqual({ schemeOverview: '', legacyDetails: [] });
  });
});
