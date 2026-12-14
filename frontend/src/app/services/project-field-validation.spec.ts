import { FormArray, FormControl, FormGroup } from '@angular/forms';
import { hasFormatErrors, installProjectValidation, ProjectEditorForms, restorePosition, serializePosition } from './project-field-validation';

describe('Project field validation', () => {
  let forms: ProjectEditorForms;
  let validation: ReturnType<typeof installProjectValidation>;
  beforeEach(() => {
    forms = {
      main: new FormGroup({ projectName: new FormControl(''), firstNamePI: new FormControl(''),
        emailPI: new FormControl(''), groupMemberRows: new FormArray([]) }),
      primaryFunding: new FormGroup({ fundingOverviewRows: new FormArray([]) }),
      scope: new FormGroup({ modality: new FormControl('') }),
      contacts: new FormGroup({ ttoContractName: new FormControl(''), collaborationName: new FormControl('') }),
      outputs: new FormGroup({ outputQuantity: new FormControl('') }),
      otr: new FormGroup({ otrDate: new FormControl('') }),
    };
    validation = installProjectValidation(forms);
  });
  afterEach(() => validation.destroy());

  it('permits missing required fields through navigation but not completion', () => {
    expect(forms.main.invalid).toBeTrue();
    expect(validation.stepControls[0].valid).toBeTrue();
    expect(hasFormatErrors(forms.main)).toBeFalse();
  });
  it('rejects malformed emails and clears the navigation error on correction', () => {
    forms.main.get('emailPI')?.setValue('person@host');
    expect(validation.stepControls[0].invalid).toBeTrue();
    forms.main.get('emailPI')?.setValue('person+test@cam.ac.uk');
    expect(validation.stepControls[0].valid).toBeTrue();
  });
  it('requires a primary funding row for completion but permits an empty draft step', () => {
    const rows = forms.primaryFunding.get('fundingOverviewRows');
    expect(rows?.hasError('required')).toBeTrue();
    expect(forms.primaryFunding.invalid).toBeTrue();
    expect(validation.stepControls[1].valid).toBeTrue();
  });
  it('allows international names and punctuation but rejects digits only in personal names', () => {
    forms.main.get('firstNamePI')?.setValue('Élodie O’Neill-Smith');
    expect(hasFormatErrors(forms.main)).toBeFalse();
    forms.main.get('firstNamePI')?.setValue('Person2');
    expect(hasFormatErrors(forms.main)).toBeTrue();
    forms.contacts.get('collaborationName')?.setValue('Lab 2');
    expect(forms.contacts.valid).toBeTrue();
  });
  it('installs validators on newly added and hydrated rows', () => {
    const members = forms.main.get('groupMemberRows');
    if (!(members instanceof FormArray)) throw new Error('Missing member array');
    const row = new FormGroup({ emailPostDoc: new FormControl('invalid'), positionPostDoc: new FormControl('Other'),
      positionPostDocOther: new FormControl('') });
    members.push(row);
    expect(row.get('emailPostDoc')?.hasError('email')).toBeTrue();
    row.get('emailPostDoc')?.setValue('');
    expect(hasFormatErrors(row)).toBeFalse();
    expect(row.hasError('required')).toBeTrue();
    row.get('positionPostDocOther')?.setValue('Research fellow');
    expect(row.valid).toBeTrue();
  });
  it('rejects impossible dates and reversed funding ranges', () => {
    forms.otr.get('otrDate')?.setValue('2026-02-30');
    expect(hasFormatErrors(forms.otr)).toBeTrue();
    forms.otr.get('otrDate')?.setValue('2026-02-28');
    expect(hasFormatErrors(forms.otr)).toBeFalse();
    const rows = forms.primaryFunding.get('fundingOverviewRows');
    if (!(rows instanceof FormArray)) throw new Error('Missing funding array');
    const row = new FormGroup({ fundingOverviewStartDate: new FormControl('2026-05-01'),
      fundingOverviewEndDate: new FormControl('2026-04-01') });
    rows.push(row);
    expect(row.hasError('dateOrder')).toBeTrue();
    row.get('fundingOverviewEndDate')?.setValue('2026-05-01');
    expect(row.valid).toBeTrue();
  });
  it('rejects negative and fractional counts without requiring optional counts', () => {
    const count = forms.outputs.get('outputQuantity');
    for (const value of ['-1', '1.2', 'abc']) {
      count?.setValue(value);
      expect(count?.invalid).toBeTrue();
    }
    for (const value of ['', '0', '12']) {
      count?.setValue(value);
      expect(count?.valid).toBeTrue();
    }
  });
  it('does not ignore datepicker parse errors or group-level errors', () => {
    const input = new FormControl('');
    input.setErrors({ matDatepickerParse: true });
    expect(hasFormatErrors(input)).toBeTrue();
    const group = new FormGroup({ input });
    group.setErrors({ dateOrder: true });
    expect(hasFormatErrors(group)).toBeTrue();
  });
  it('round-trips custom positions through the existing string field', () => {
    const custom = restorePosition('Clinical entrepreneur', ['PHD', 'POSTDOC']);
    expect(custom).toEqual({ position: 'Other', other: 'Clinical entrepreneur' });
    expect(serializePosition(custom.position, custom.other)).toBe('Clinical entrepreneur');
    expect(restorePosition('PHD', ['PHD', 'POSTDOC'])).toEqual({ position: 'PHD', other: '' });
  });

  it('accepts 255-character short text and rejects 256 characters in every section', () => {
    const samples = [
      { group: forms.main, key: 'otherInforPI' },
      { group: forms.contacts, key: 'externalAdvisorsOutcome' },
      { group: forms.contacts, key: 'subContractorsOtherInfo' },
      { group: forms.contacts, key: 'ppiOutcome' },
      { group: forms.scope, key: 'areaOfExpertise1' },
      { group: forms.otr, key: 'otrOtherInfo' },
      { group: forms.outputs, key: 'output' },
      { group: forms.primaryFunding, key: 'schemeOverviewOther' },
    ];
    for (const { group, key } of samples) {
      const control = new FormControl('x'.repeat(255));
      group.addControl(key, control);
      expect(control.hasError('maxlength')).toBeFalse();
      control.setValue('x'.repeat(256));
      expect(control.hasError('maxlength')).toBeTrue();
      expect(hasFormatErrors(group)).toBeTrue();
    }
  });

  it('counts selection brackets and comma-space separators as stored by Java', () => {
    const control = forms.scope.get('modality');
    control?.setValue(['x'.repeat(253)]);
    expect(control?.hasError('maxlength')).toBeFalse();
    control?.setValue(['x'.repeat(254)]);
    expect(control?.getError('maxlength')).toEqual({ requiredLength: 255, actualLength: 256 });
    control?.setValue(['x'.repeat(125), 'y'.repeat(126)]);
    expect(control?.hasError('maxlength')).toBeFalse();
    control?.setValue(['x'.repeat(126), 'y'.repeat(126)]);
    expect(control?.hasError('maxlength')).toBeTrue();
  });

  it('applies serialized limits to funding selections too', () => {
    const selection = new FormControl(['x'.repeat(254)]);
    forms.primaryFunding.addControl('fundingOverview', selection);
    expect(selection.hasError('maxlength')).toBeTrue();
    selection.setValue(['UKRI']);
    expect(selection.hasError('maxlength')).toBeFalse();
  });

  it('does not impose varchar limits on database TEXT fields', () => {
    for (const key of ['projectBackground', 'briefDescription', 'aimsOverview', 'aims', 'output_description']) {
      const control = new FormControl('x'.repeat(256));
      forms.scope.addControl(key, control);
      expect(control.valid).toBeTrue();
    }
  });

  it('limits custom positions before serializing into the existing varchar field', () => {
    const members = forms.main.get('groupMemberRows');
    if (!(members instanceof FormArray)) throw new Error('Missing member array');
    const row = new FormGroup({ positionPostDoc: new FormControl('Other'),
      positionPostDocOther: new FormControl('x'.repeat(256)) });
    members.push(row);
    expect(row.get('positionPostDocOther')?.hasError('maxlength')).toBeTrue();
    row.get('positionPostDocOther')?.setValue('x'.repeat(255));
    expect(row.valid).toBeTrue();
  });

  it('counts astral Unicode letters as one database character rather than two UTF-16 units', () => {
    const name = forms.main.get('firstNamePI');
    name?.setValue('\u{10400}'.repeat(255));
    expect(name?.valid).toBeTrue();
    name?.setValue('\u{10400}'.repeat(256));
    expect(name?.getError('maxlength')).toEqual({ requiredLength: 255, actualLength: 256 });
    const selection = forms.scope.get('modality');
    selection?.setValue(['\u{10400}'.repeat(253)]);
    expect(selection?.valid).toBeTrue();
    selection?.setValue(['\u{10400}'.repeat(254)]);
    expect(selection?.getError('maxlength')).toEqual({ requiredLength: 255, actualLength: 256 });
  });

  it('uses the backend email atom, label and length rules', () => {
    const input = forms.main.get('emailPI');
    for (const value of ['a..b@example.org', '.a@example.org', 'a@-example.org',
      'a@example-.org', 'a'.repeat(65) + '@example.org', 'é@example.org']) {
      input?.setValue(value);
      expect(input?.hasError('email')).toBeTrue();
    }
    for (const value of ['first.last+tag@sub.cam.ac.uk', "o'neill@example.org", 'a@b.co']) {
      input?.setValue(value);
      expect(input?.hasError('email')).toBeFalse();
    }
    input?.setValue('a'.repeat(64) + '@' + 'b'.repeat(63) + '.' + 'c'.repeat(63) + '.' + 'd'.repeat(61));
    expect(input?.hasError('email')).toBeFalse();
    input?.setValue('a'.repeat(64) + '@' + 'b'.repeat(63) + '.' + 'c'.repeat(63) + '.' + 'd'.repeat(62));
    expect(input?.hasError('email')).toBeTrue();
  });
  it('explains invalid fields without exposing their entered values', () => {
    forms.main.get('emailPI')?.setValue('invalid-private-value');
    expect(validation.messages[0]).toContain('email PI: Enter a valid email address.');
    expect(validation.messages[0].join(' ')).not.toContain('invalid-private-value');
    forms.main.get('emailPI')?.setValue('valid@example.org');
    expect(validation.messages[0]).toEqual([]);
  });
});
