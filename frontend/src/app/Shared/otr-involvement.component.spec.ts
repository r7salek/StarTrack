import { TestBed } from '@angular/core/testing';
import { FormArray, FormGroup } from '@angular/forms';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { OtrInvolvementComponent } from './otr-involvement.component';
import { createOtrRow } from '../services/otr-involvement';

describe('OtrInvolvementComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [OtrInvolvementComponent, NoopAnimationsModule] }).compileComponents();
  });

  it('adds and removes independently funded personnel entries through the controls', () => {
    const fixture = TestBed.createComponent(OtrInvolvementComponent);
    fixture.componentInstance.rows = new FormArray<FormGroup>([]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No OTR involvement recorded yet');
    fixture.nativeElement.querySelector('header button').click();
    fixture.detectChanges();
    fixture.componentInstance.rows.at(0).patchValue({ otrTeamMember: 'Alex Smith', roles: ['project-manager'], fundingSource: 'project-grant', allocatedAmount: '100.10' });
    fixture.nativeElement.querySelector('header button').click();
    fixture.componentInstance.rows.at(1).patchValue({ otrTeamMember: 'Alex Smith', roles: ['regulatory-adviser'], fundingSource: 'external', allocatedAmount: '50.20' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('mat-select[formControlName="roles"]').length).toBe(2);
    expect(fixture.nativeElement.textContent).toContain('£150.30');
    expect(fixture.nativeElement.querySelectorAll('input[formControlName="involvementEndDate"]').length).toBe(2);
    fixture.nativeElement.querySelector('button[aria-label="Remove OTR entry 1"]').click();
    fixture.detectChanges();
    expect(fixture.componentInstance.rows.length).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('£50.20');
  });

  it('shows structured allocations and historical records in read-only review', () => {
    const fixture = TestBed.createComponent(OtrInvolvementComponent);
    fixture.componentInstance.readOnly = true;
    fixture.componentInstance.records = [{ involvementType: 'personnel', otrTeamMember: 'Alex Smith', roles: ['digital-ai-adviser'], fundingSource: 'otr-internal', allocatedAmount: '123.45', currency: 'GBP', involvementStartDate: '2027-07-01', involvementEndDate: '2029-06-30' },
      { otrTeamMember: 'Earlier Member', otrRole: 'Original role', otrFunding: 'Original funding' }];
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Digital Health / AI Adviser');
    expect(fixture.nativeElement.textContent).toContain('£123.45');
    expect(fixture.nativeElement.textContent).toContain('2027-07-01 to 2029-06-30');
    expect(fixture.nativeElement.textContent).toContain('Historical OTR record');
    expect(fixture.nativeElement.textContent).toContain('Original funding');
    expect(fixture.nativeElement.querySelectorAll('button').length).toBe(0);
  });

  it('does not change historical fields when rendered for editing', () => {
    const fixture = TestBed.createComponent(OtrInvolvementComponent);
    const record = { otrTeamMember: 'Old Member', otrRole: 'Mixed duties', otrFunding: 'Old grant notes', otrDate: '2026-01-02T03:04:05.123Z', otrOtherInfo: 'Notes' };
    fixture.componentInstance.rows = new FormArray([createOtrRow(record)]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Original recorded date');
    expect(fixture.componentInstance.rows.at(0).value.otrDate).toBe(record.otrDate);
    expect(fixture.nativeElement.querySelectorAll('mat-select').length).toBe(0);
  });
});
