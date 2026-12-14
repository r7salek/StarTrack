import { createOtrRow, meaningfulOtr, OTR_ROLES, otrAllocationTotal, serializeOtrRows } from './otr-involvement';
import { hasFormatErrors } from './project-field-validation';

const entry = { involvementType: 'personnel', otrTeamMember: 'Alex Smith', roles: ['project-manager', 'regulatory-adviser'],
  fundingSource: 'project-grant', fundingReference: 'Award A', allocatedAmount: '25000.25', currency: 'GBP', fte: '0.2',
  involvementStartDate: '2027-08-01', involvementEndDate: '2029-07-31' };

describe('OTR involvement', () => {
  it('serializes separate same-person funding periods with roles and exact decimal amounts', () => {
    const first = createOtrRow(entry);
    const second = createOtrRow({ ...entry, fundingSource: 'otr-internal', fundingReference: 'OTR award', allocatedAmount: '1000.10', involvementStartDate: '2029-08-01', involvementEndDate: '2030-01-31' });
    expect(first.valid).toBeTrue();
    const payload = serializeOtrRows([first.value, second.value]);
    expect(payload.length).toBe(2);
    expect(payload.map(row => row.fundingSource)).toEqual(['project-grant', 'otr-internal']);
    expect(payload[0]).toEqual(jasmine.objectContaining(entry));
    expect(otrAllocationTotal([first.value, second.value])).toBe('26000.35');
  });

  it('preserves legacy text and date without inferring roles or an amount', () => {
    const original = { otrTeamMember: 'Dr Historical Member', otrRole: 'Original mixed role', otrFunding: 'Earlier funding notes', otrDate: '2026-01-02T03:04:05.123Z', otrOtherInfo: 'Original notes' };
    const row = createOtrRow(original);
    expect(row.value.involvementType).toBeNull();
    expect(row.valid).toBeTrue();
    expect(serializeOtrRows([row.value])).toEqual([original]);
    expect(otrAllocationTotal([row.value])).toBeNull();
  });

  it('omits only fully empty legacy placeholders and retains notes-only records', () => {
    expect(meaningfulOtr({ otrTeamMember: '', otrRole: '', otrFunding: '', otrDate: null, otrOtherInfo: '' })).toBeFalse();
    expect(serializeOtrRows([createOtrRow({}).value])).toEqual([]);
    expect(serializeOtrRows([createOtrRow({ otrOtherInfo: 'Recorded support' }).value]).length).toBe(1);
  });

  it('allows incomplete drafts but requires completed typed entries before final save', () => {
    const row = createOtrRow();
    expect(row.invalid).toBeTrue();
    expect(hasFormatErrors(row)).toBeFalse();
    expect(serializeOtrRows([row.value])[0].allocatedAmount).toBeNull();
    row.patchValue(entry);
    expect(row.valid).toBeTrue();
  });

  it('includes all future roles and requires details for Other selections', () => {
    expect(OTR_ROLES.map(role => role.id)).toContain('digital-ai-adviser');
    expect(OTR_ROLES.map(role => role.id)).toContain('clinical-translation-adviser');
    expect(OTR_ROLES.map(role => role.id)).toContain('commercialisation-adviser');
    expect(OTR_ROLES.map(role => role.id)).toContain('impact-evaluation-adviser');
    const row = createOtrRow({ ...entry, roles: ['other'], fundingSource: 'other' });
    expect(row.hasError('required')).toBeTrue();
    row.patchValue({ roleOther: 'Technical adviser', fundingSourceOther: 'Partner support' });
    expect(row.valid).toBeTrue();
  });

  it('rejects unknown or repeated role selections and unknown funding sources', () => {
    const row = createOtrRow(entry);
    for (const roles of [['invented'], ['project-manager', 'project-manager'], 'project-manager']) {
      row.get('roles')!.setValue(roles);
      expect(row.get('roles')!.hasError('selection')).toBeTrue();
    }
    row.get('fundingSource')!.setValue('invented');
    expect(row.get('fundingSource')!.hasError('selection')).toBeTrue();
  });

  it('drops inactive Other descriptions when roles and funding selections change', () => {
    const row = createOtrRow({ ...entry, roles: ['other'], roleOther: 'Specialist', fundingSource: 'other', fundingSourceOther: 'Partner support' });
    row.patchValue({ roles: ['project-manager'], fundingSource: 'project-grant' });
    const payload = serializeOtrRows([row.value])[0];
    expect(payload.roleOther).toBe('');
    expect(payload.fundingSourceOther).toBe('');
    expect(payload.roles).toEqual(['project-manager']);
    expect(payload.fundingSource).toBe('project-grant');
  });

  it('rejects negative, overprecision and oversized allocations without losing pennies', () => {
    const row = createOtrRow(entry);
    for (const amount of ['-1', '0.001', '100000000000000000', '1e3']) {
      row.get('allocatedAmount')!.setValue(amount);
      expect(row.get('allocatedAmount')!.hasError('money')).toBeTrue();
    }
    row.get('allocatedAmount')!.setValue('0');
    expect(row.get('allocatedAmount')!.valid).toBeTrue();
    expect(otrAllocationTotal([{ ...entry, allocatedAmount: '99999999999999999.98' }, { ...entry, allocatedAmount: '0.01' }])).toBe('99999999999999999.99');
  });

  it('validates optional FTE within zero to one with two decimal places', () => {
    const row = createOtrRow(entry);
    for (const value of ['-0.1', '1.01', '0.001', '20%']) {
      row.get('fte')!.setValue(value);
      expect(row.get('fte')!.hasError('fte')).toBeTrue();
    }
    for (const value of [null, '', '0', '0.25', '1.00']) {
      row.get('fte')!.setValue(value);
      expect(row.get('fte')!.valid).toBeTrue();
    }
  });

  it('validates the independent involvement period and member name', () => {
    const row = createOtrRow(entry);
    row.get('involvementStartDate')!.setValue('2027-02-30');
    expect(row.get('involvementStartDate')!.hasError('date')).toBeTrue();
    row.patchValue({ involvementStartDate: '2031-01-01', involvementEndDate: '2030-12-31' });
    expect(row.hasError('dateOrder')).toBeTrue();
    row.patchValue({ involvementStartDate: '2030-12-31' });
    expect(row.valid).toBeTrue();
    row.get('otrTeamMember')!.setValue('Alex2 Smith');
    expect(row.get('otrTeamMember')!.hasError('personalName')).toBeTrue();
  });
});
