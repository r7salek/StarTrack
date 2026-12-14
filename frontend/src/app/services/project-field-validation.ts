import { AbstractControl, FormArray, FormControl, FormGroup, ValidatorFn, Validators } from '@angular/forms';
import { Subscription } from 'rxjs';

export interface ProjectEditorForms {
  main: FormGroup;
  primaryFunding: FormGroup;
  scope: FormGroup;
  contacts: FormGroup;
  outputs: FormGroup;
  otr: FormGroup;
}

const blank = (value: unknown): boolean => value == null || value === '' ||
  (typeof value === 'string' && !value.trim()) || (Array.isArray(value) && value.length === 0);

const personalName: ValidatorFn = control => blank(control.value) ||
  (typeof control.value === 'string' && /^[\p{L}\p{M}]+(?:[ '\u2019-][\p{L}\p{M}]+)*$/u.test(control.value.trim()))
  ? null : { personalName: true };

const email: ValidatorFn = control => {
  if (blank(control.value)) return null;
  return typeof control.value === 'string' &&
    control.value.length <= 254 && !/\s/.test(control.value) &&
    /^(?=.{1,64}@)[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+(?:\.[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+)*@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$/.test(control.value)
    ? null : { email: true };
};

const wholeNumber: ValidatorFn = control => blank(control.value) ||
  ((typeof control.value === 'number' || typeof control.value === 'string') &&
    /^\d+$/.test(String(control.value)) && Number.isSafeInteger(Number(control.value)))
  ? null : { wholeNumber: true };

function dateValue(value: unknown): number | null {
  if (value instanceof Date) return Number.isFinite(value.getTime()) ? value.getTime() : null;
  if (typeof value !== 'string') return null;
  const match = /^(\d{4})-(\d{2})-(\d{2})(?:T.*)?$/.exec(value);
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const date = new Date(0);
  date.setUTCFullYear(year, month - 1, day);
  date.setUTCHours(0, 0, 0, 0);
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) return null;
  if (value.includes('T') && !Number.isFinite(Date.parse(value))) return null;
  return date.getTime();
}

const validDate: ValidatorFn = control => blank(control.value) || dateValue(control.value) !== null
  ? null : { date: true };

const dateOrder: ValidatorFn = group => {
  const start = dateValue(group.get('fundingOverviewStartDate')?.value);
  const end = dateValue(group.get('fundingOverviewEndDate')?.value);
  return start !== null && end !== null && end < start ? { dateOrder: true } : null;
};

const roleOther: ValidatorFn = group => group.get('positionPostDoc')?.value === 'Other' &&
  blank(group.get('positionPostDocOther')?.value) ? { required: true } : null;

const requiredText: ValidatorFn = control => blank(control.value) ? { required: true } : null;
const conditionalOther: ValidatorFn = group => {
  const pairs = [['fundingOverview', 'fundingOverviewOther'], ['schemeOverview', 'schemeOverviewOther'],
    ['modality', 'modality1'], ['areaOfExpertise', 'areaOfExpertise1']];
  return pairs.some(([selection, details]) => {
    const value: unknown = group.get(selection)?.value;
    return (value === 'Other (please specify)' || (Array.isArray(value) && value.includes('Other (please specify)')))
      && blank(group.get(details)?.value);
  }) ? { required: true } : null;
};
const names = new Set(['firstNamePI', 'lastNamePI', 'firstNamePostDoc', 'lastNamePostDoc',
  'ttoContractName', 'externalAdvisorsName']);
const emails = new Set(['emailPI', 'emailPostDoc', 'ttoContractEmail', 'collaborationEmail',
  'externalAdvisorsEmail', 'subContractorsEmail']);
const dates = new Set(['fundingOverviewStartDate', 'fundingOverviewEndDate', 'otrDate',
  'externalAdvisorsMeeting', 'ppiMeeting']);
const numbers = new Set(['valueOverview', 'outputQuantity']);

// V1 stores these fields as varchar(255); long descriptions and grant aims are TEXT.
const shortTextFields = new Set([
  'projectName', 'firstNamePI', 'lastNamePI', 'emailPI', 'departmentPI', 'crsidPI', 'otherInforPI',
  'ttoContractName', 'ttoContractEmail', 'ttoContractOtherInfo', 'modalityOther', 'modality1',
  'areaOfExpertiseOther', 'areaOfExpertise1', 'readiness',
  'firstNamePostDoc', 'lastNamePostDoc', 'emailPostDoc', 'departmentPostDoc', 'crsidPostDoc',
  'otherInforPostDoc', 'positionPostDoc', 'positionPostDocOther',
  'collaboration', 'collaborationEmail', 'collaborationLocation', 'collaborationName', 'collaborationOtherInfo',
  'externalAdvisorsEmail', 'externalAdvisorsExpertise', 'externalAdvisorsName',
  'externalAdvisorsOrganisation', 'externalAdvisorsOutcome',
  'subContractorsEmail', 'subContractorsExpertise', 'subContractorsName',
  'subContractorsOrganisation', 'subContractorsOtherInfo',
  'ppiContact', 'ppiGroup', 'ppiOutcome', 'otrFunding', 'otrOtherInfo', 'otrRole', 'otrTeamMember',
  'output', 'confirmation',
  'fundingOverviewNIHR', 'fundingOverviewNIHROther', 'fundingOverviewOther',
  'fundingOverviewUKRIMRC', 'fundingOverviewUKRIMRCOther', 'fundingOverviewWellcomeTrust',
  'fundingOverviewWellcomeTrustOther', 'grantNumberOverview', 'schemeOverview',
  'schemeOverviewOther', 'worktribeNumberOverview',
  'fundingNIHR', 'fundingNIHROther', 'fundingOther', 'fundingUKRIMRC', 'fundingUKRIMRCOther',
  'fundingWellcomeTrust', 'fundingWellcomeTrustOther', 'grantNumber', 'scheme', 'schemeOther', 'worktribeNumber',
]);
const serializedSelections = new Set(['modality', 'areaOfExpertise', 'fundingOverview', 'funding']);
const shortTextLength: ValidatorFn = control => {
  const value: unknown = control.value;
  if (typeof value !== 'string') return null;
  const actualLength = Array.from(value).length;
  return actualLength <= 255 ? null : { maxlength: { requiredLength: 255, actualLength } };
};
const selectionLength: ValidatorFn = control => {
  const value: unknown = control.value;
  if (value == null || value === '') return null;
  if (!Array.isArray(value) || value.some(item => typeof item !== 'string')) return { selection: true };
  // ProjectCreateService uses Java List.toString(): brackets plus comma-space separators.
  const actualLength = Array.from(`[${value.join(', ')}]`).length;
  return actualLength <= 255 ? null : { maxlength: { requiredLength: 255, actualLength } };
};

export function hasFormatErrors(control: AbstractControl): boolean {
  if (control.disabled) return false;
  if (control.pending || Object.keys(control.errors || {}).some(key => key !== 'required')) return true;
  if (control instanceof FormArray) return control.controls.some(hasFormatErrors);
  if (control instanceof FormGroup) return Object.values(control.controls).some(hasFormatErrors);
  return false;
}

function fieldMessages(control: AbstractControl, path = ''): string[] {
  if (control.disabled) return [];
  const messages: string[] = [];
  const rules: Record<string, string> = {
    maxlength: 'Use 255 characters or fewer, including separators between selected options.',
    selection: 'Select valid options.', email: 'Enter a valid email address.',
    personalName: 'Use letters, spaces, apostrophes or hyphens, without numbers.',
    wholeNumber: 'Enter a non-negative whole number.', max: 'The number is too large.',
    date: 'Enter a valid date.', matDatepickerParse: 'Enter a valid date.',
    dateOrder: 'End date cannot precede start date.',
    url: 'Enter an http or https link.', money: 'Enter a non-negative amount with at most two decimal places.',
    fte: 'Enter FTE between 0 and 1, with at most two decimal places.',
  };
  for (const key of Object.keys(control.errors || {})) {
    if (rules[key]) messages.push(`${path || 'This section'}: ${rules[key]}`);
  }
  if (control instanceof FormArray) {
    if (control.touched && control.hasError('required')) messages.push(`${path}: Add at least one row.`);
    control.controls.forEach((child, index) => messages.push(...fieldMessages(child, `${path} ${index + 1}`)));
  } else if (control instanceof FormGroup) {
    Object.entries(control.controls).forEach(([key, child]) => {
      const label = key.replace(/([a-z])([A-Z])/g, '$1 $2').replace(/_/g, ' ');
      messages.push(...fieldMessages(child, path ? `${path}, ${label}` : label));
    });
  }
  return messages;
}

/** Keep real completeness validators; expose format-only controls to the linear stepper. */
export function installProjectValidation(forms: ProjectEditorForms): {
  stepControls: FormControl[];
  messages: string[][];
  refresh: () => void;
  destroy: () => void;
} {
  const groups = [forms.main, forms.primaryFunding, forms.scope, forms.contacts, forms.outputs, forms.otr];
  const stepControls = groups.map(() => new FormControl(''));
  const messages = groups.map(() => [] as string[]);
  const seen = new WeakSet<AbstractControl>();
  const subscription = new Subscription();
  let refreshing = false;
  const visit = (control: AbstractControl, key: string): void => {
    if (control instanceof FormArray) {
      control.controls.forEach(child => visit(child, key));
      if (!seen.has(control) && ['fundingOverviewRows', 'collaborationRows'].includes(key)) {
        control.addValidators(requiredText);
      }
    }
    if (control instanceof FormGroup) {
      Object.entries(control.controls).forEach(([name, child]) => visit(child, name));
      if (!seen.has(control)) {
        control.addValidators(conditionalOther);
        if (control.get('fundingOverviewStartDate')) control.addValidators(dateOrder);
        if (control.get('positionPostDoc')) control.addValidators(roleOther);
      }
    } else if (!(control instanceof FormArray) && !seen.has(control)) {
      if (names.has(key)) control.addValidators(personalName);
      if (emails.has(key)) control.addValidators(email);
      if (dates.has(key)) control.addValidators(validDate);
      if (numbers.has(key)) control.addValidators(wholeNumber);
      if (key === 'valueOverview') control.addValidators(Validators.max(2147483647));
      if (shortTextFields.has(key)) control.addValidators(shortTextLength);
      if (serializedSelections.has(key)) control.addValidators(selectionLength);
      if (['projectName', 'firstNamePI', 'lastNamePI', 'emailPI', 'departmentPI', 'crsidPI',
        'fundingOverview', 'schemeOverview', 'modality', 'areaOfExpertise', 'collaboration'].includes(key)) {
        control.addValidators(requiredText);
      }
    }
    seen.add(control);
    control.updateValueAndValidity({ onlySelf: true, emitEvent: false });
  };
  const refresh = (): void => {
    if (refreshing) return;
    refreshing = true;
    groups.forEach((group, index) => {
      visit(group, '');
      stepControls[index].setErrors(hasFormatErrors(group) ? { format: true } : null);
      messages[index] = fieldMessages(group);
    });
    refreshing = false;
  };
  groups.forEach(group => {
    subscription.add(group.valueChanges.subscribe(refresh));
    subscription.add(group.statusChanges.subscribe(refresh));
  });
  refresh();
  return { stepControls, messages, refresh, destroy: () => subscription.unsubscribe() };
}

export function serializePosition(position: string, other: string): string {
  return position === 'Other' ? other.trim() || 'Other' : position;
}

export function restorePosition(value: string, options: readonly string[]): { position: string; other: string } {
  return !value || value === 'Other' || options.includes(value) ? { position: value, other: '' } : { position: 'Other', other: value };
}
