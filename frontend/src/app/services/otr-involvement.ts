/// <reference lib="es2020.bigint" />
import { FormControl, FormGroup, ValidatorFn, Validators } from '@angular/forms';
import { OTRRowsResponse } from '../models/projectUpdate';
import { formatOutputMoney } from './knowledge-outputs';

export const OTR_ROLES = [
  { id: 'project-manager', label: 'Project Manager' },
  { id: 'programme-manager', label: 'Programme Manager' },
  { id: 'research-facilitator', label: 'Translational Research Facilitator' },
  { id: 'regulatory-adviser', label: 'Regulatory Manager / Adviser' },
  { id: 'quality-adviser', label: 'Quality / QMS Adviser' },
  { id: 'ppie-adviser', label: 'PPIE Lead / Adviser' },
  { id: 'partnerships-liaison', label: 'Partnerships / Industry Liaison' },
  { id: 'project-administrator', label: 'Project Administrator' },
  { id: 'portfolio-adviser', label: 'Strategic / Portfolio Adviser' },
  { id: 'digital-ai-adviser', label: 'Digital Health / AI Adviser' },
  { id: 'clinical-translation-adviser', label: 'Clinical Translation Adviser' },
  { id: 'commercialisation-adviser', label: 'Commercialisation Adviser' },
  { id: 'impact-evaluation-adviser', label: 'Impact / Evaluation Adviser' },
  { id: 'other', label: 'Other — please specify' },
] as const;

export const OTR_FUNDING_SOURCES = [
  { id: 'project-grant', label: 'Project grant' },
  { id: 'otr-internal', label: 'OTR grant / internal funding' },
  { id: 'external', label: 'External funding' },
  { id: 'other', label: 'Other — please specify' },
] as const;

const blank = (value: unknown): boolean => value == null || value === '' ||
  (typeof value === 'string' && !value.trim()) || (Array.isArray(value) && !value.length);
const required: ValidatorFn = control => blank(control.value) ? { required: true } : null;
const name: ValidatorFn = control => blank(control.value) ||
  /^[\p{L}\p{M}]+(?:[ '\u2019-][\p{L}\p{M}]+)*$/u.test(String(control.value).trim()) ? null : { personalName: true };
const money: ValidatorFn = control => blank(control.value) || /^\d{1,17}(?:\.\d{1,2})?$/.test(String(control.value)) ? null : { money: true };
const fte: ValidatorFn = control => blank(control.value) || /^(?:0(?:\.\d{1,2})?|1(?:\.0{1,2})?)$/.test(String(control.value)) ? null : { fte: true };
const date: ValidatorFn = control => {
  if (blank(control.value)) return null;
  const value = String(control.value);
  const parsed = new Date(value);
  return /^(?!0000)\d{4}-\d{2}-\d{2}$/.test(value) && Number.isFinite(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value ? null : { date: true };
};
const roleSelection: ValidatorFn = control => blank(control.value) ||
  (Array.isArray(control.value) && control.value.every(id => OTR_ROLES.some(role => role.id === id)) && new Set(control.value).size === control.value.length) ? null : { selection: true };
const sourceSelection: ValidatorFn = control => blank(control.value) || OTR_FUNDING_SOURCES.some(source => source.id === control.value) ? null : { selection: true };
const otherDetails: ValidatorFn = group =>
  (Array.isArray(group.get('roles')?.value) && group.get('roles')?.value.includes('other') && blank(group.get('roleOther')?.value)) ||
  (group.get('fundingSource')?.value === 'other' && blank(group.get('fundingSourceOther')?.value)) ? { required: true } : null;
const dateOrder: ValidatorFn = group => {
  const start = group.get('involvementStartDate');
  const end = group.get('involvementEndDate');
  return start?.value && end?.value && !start.hasError('date') && !end.hasError('date') && start.value > end.value ? { dateOrder: true } : null;
};

export function meaningfulOtr(value: Record<string, unknown> | OTRRowsResponse): boolean {
  return !blank(value.involvementType) || ['otrTeamMember', 'otrRole', 'otrFunding', 'otrDate', 'otrOtherInfo'].some(key => !blank(value[key as keyof typeof value]));
}

export function createOtrRow(value: Record<string, unknown> = { involvementType: 'personnel' }): FormGroup {
  const typed = value['involvementType'] === 'personnel';
  return new FormGroup({
    involvementType: new FormControl(value['involvementType'] ?? null, control => !control.value || control.value === 'personnel' ? null : { selection: true }),
    otrTeamMember: new FormControl(value['otrTeamMember'] ?? '', typed ? [required, name, Validators.maxLength(255)] : Validators.maxLength(255)),
    otrRole: new FormControl(value['otrRole'] ?? ''),
    otrFunding: new FormControl(value['otrFunding'] ?? ''),
    otrDate: new FormControl(value['otrDate'] ?? null),
    otrOtherInfo: new FormControl(value['otrOtherInfo'] ?? '', Validators.maxLength(255)),
    roles: new FormControl(value['roles'] ?? [], typed ? [required, roleSelection] : roleSelection),
    roleOther: new FormControl(value['roleOther'] ?? '', Validators.maxLength(255)),
    fundingSource: new FormControl(value['fundingSource'] ?? '', typed ? [required, sourceSelection] : sourceSelection),
    fundingSourceOther: new FormControl(value['fundingSourceOther'] ?? '', Validators.maxLength(255)),
    fundingReference: new FormControl(value['fundingReference'] ?? '', Validators.maxLength(255)),
    allocatedAmount: new FormControl(value['allocatedAmount'] ?? null, typed ? [required, money] : money),
    currency: new FormControl(value['currency'] ?? (typed ? 'GBP' : null)),
    fte: new FormControl(value['fte'] ?? null, fte),
    involvementStartDate: new FormControl(value['involvementStartDate'] ?? '', typed ? [required, date] : date),
    involvementEndDate: new FormControl(value['involvementEndDate'] ?? '', typed ? [required, date] : date),
  }, { validators: typed ? [otherDetails, dateOrder] : [] });
}

export function serializeOtrRows(values: Record<string, unknown>[]): OTRRowsResponse[] {
  return values.filter(meaningfulOtr).map(value => {
    const base = { otrTeamMember: String(value['otrTeamMember'] ?? ''), otrRole: String(value['otrRole'] ?? ''),
      otrFunding: String(value['otrFunding'] ?? ''), otrDate: value['otrDate'] as string | Date | null,
      otrOtherInfo: String(value['otrOtherInfo'] ?? '') };
    if (value['involvementType'] !== 'personnel') return base;
    return { ...base, otrRole: '', otrFunding: '', otrDate: null, involvementType: 'personnel',
      roles: value['roles'] as string[], roleOther: Array.isArray(value['roles']) && value['roles'].includes('other') ? String(value['roleOther'] ?? '') : '',
      fundingSource: blank(value['fundingSource']) ? null : String(value['fundingSource']), fundingSourceOther: value['fundingSource'] === 'other' ? String(value['fundingSourceOther'] ?? '') : '',
      fundingReference: String(value['fundingReference'] ?? ''), currency: 'GBP',
      allocatedAmount: blank(value['allocatedAmount']) ? null : String(value['allocatedAmount']),
      fte: blank(value['fte']) ? null : String(value['fte']),
      involvementStartDate: blank(value['involvementStartDate']) ? null : String(value['involvementStartDate']),
      involvementEndDate: blank(value['involvementEndDate']) ? null : String(value['involvementEndDate']) };
  });
}

export const otrMoney = formatOutputMoney;
export function otrRoleLabels(roles: unknown): string {
  return Array.isArray(roles) ? roles.map(id => OTR_ROLES.find(role => role.id === id)?.label ?? String(id)).join(', ') : '';
}
export function otrFundingLabel(id: unknown): string {
  return OTR_FUNDING_SOURCES.find(source => source.id === id)?.label ?? String(id ?? '');
}
export function otrAllocationTotal(values: Record<string, unknown>[]): string | null {
  let pennies = BigInt(0);
  let recorded = false;
  for (const row of values) {
    if (row['involvementType'] !== 'personnel' || row['currency'] !== 'GBP' || !/^\d{1,17}(?:\.\d{1,2})?$/.test(String(row['allocatedAmount']))) continue;
    const parts = String(row['allocatedAmount']).split('.');
    pennies += BigInt(parts[0]) * BigInt(100) + BigInt((parts[1] ?? '').padEnd(2, '0'));
    recorded = true;
  }
  return recorded ? `${pennies / BigInt(100)}.${String(pennies % BigInt(100)).padStart(2, '0')}` : null;
}
