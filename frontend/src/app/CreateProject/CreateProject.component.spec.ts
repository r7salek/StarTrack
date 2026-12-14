import { FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { installProjectValidation } from '../services/project-field-validation';
import { CreateProjectComponent } from './CreateProject.component';
import { Subject, of } from 'rxjs';
import { Component, ViewChild } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MatStepper, MatStepperModule } from '@angular/material/stepper';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { createOtrRow } from '../services/otr-involvement';

describe('CreateProjectComponent', () => {
  it('saves and resumes structured OTR allocations alongside unchanged legacy records', () => {
    let saved: any;
    const service = { saveDraft: (data: any) => of(saved = { id: 'otr-draft', revision: 1, data: JSON.parse(JSON.stringify(data)) }), getDraft: () => of(saved) };
    const build = (router: any) => new CreateProjectComponent(new FormBuilder(), { detectChanges: () => {} } as any,
      jasmine.createSpyObj('Notice', ['success', 'error']), { getUser: () => ({ id: 1 }) } as any, service as any, { setLocale: () => {} } as any, router);
    const component = build({});
    component.ngOnInit();
    component.form.patchValue({ projectName: 'OTR draft' });
    component.otrArr.push(createOtrRow({ involvementType: 'personnel', otrTeamMember: 'Alex Smith', roles: ['regulatory-adviser'], fundingSource: 'external', allocatedAmount: '123.45', fte: '0.2', involvementStartDate: '2027-08-01', involvementEndDate: '2029-07-31' }));
    component.otrArr.push(createOtrRow({ otrTeamMember: 'Historical Member', otrFunding: 'Original support' }));
    component.saveAsDraft();
    expect(saved.data.otrRows[0].allocatedAmount).toBe('123.45');
    expect(saved.data.otrRows[0].roles).toEqual(['regulatory-adviser']);
    component.ngOnDestroy();
    const resumed = build({ url: '/createProject?draft=otr-draft', parseUrl: () => ({ queryParams: { draft: 'otr-draft' } }) });
    resumed.ngOnInit();
    expect(resumed.otrArr.length).toBe(2);
    expect(resumed.otrArr.at(0).get('involvementEndDate')!.value).toBe('2029-07-31');
    expect(resumed.otrArr.at(1).get('involvementType')!.value).toBeNull();
    expect(resumed.otrArr.at(1).get('otrFunding')!.value).toBe('Original support');
    resumed.ngOnDestroy();
  });
  it('resumes outputs without restoring the old empty category list', () => {
    const data = { projectName: 'Saved output draft', groupMemberRows: [], collaborationRows: [],
      externalAdvisorsRows: [], subContractorsRows: [], ppiRows: [], otrRows: [], fundingOverviewRows: [],
      outputRows: [{ output: 'Empty old category', outputQuantity: null },
        { output: 'Historical publications', outputQuantity: 2 },
        { outputType: 'academic-publication', title: 'Individual publication', reference: '10.1234/example', outputQuantity: 1 }] };
    const component = new CreateProjectComponent(new FormBuilder(), { detectChanges: () => {} } as any,
      jasmine.createSpyObj('Notice', ['success', 'error']), { getUser: () => ({ id: 1 }) } as any,
      { getDraft: () => of({ id: 'saved', revision: 2, data }) } as any, { setLocale: () => {} } as any,
      { url: '/createProject?draft=saved', parseUrl: () => ({ queryParams: { draft: 'saved' } }) } as any);
    component.ngOnInit();
    expect(component.formArr.length).toBe(2);
    expect(component.formArr.at(0).get('outputQuantity')!.value).toBe(2);
    expect(component.formArr.at(1).get('reference')!.value).toBe('10.1234/example');
    expect(component.formArr.at(1).get('title')!.value).toBe('Individual publication');
    component.ngOnDestroy();
  });
  it('saves an incomplete private draft and restores its custom position and funding details', () => {
    let saved: any;
    const service = {
      saveDraft: (data: any) => {
        saved = { id: 'draft-id', revision: 1, schemaVersion: 1, data: JSON.parse(JSON.stringify(data)) };
        return of(saved);
      },
      getDraft: () => of(saved),
    };
    const notices = jasmine.createSpyObj('Notice', ['success', 'error']);
    const build = (router: any) => new CreateProjectComponent(new FormBuilder(), { detectChanges: () => {} } as any,
      notices, { getUser: () => ({ id: 1 }) } as any, service as any, { setLocale: () => {} } as any, router);
    const editor = build({});
    editor.ngOnInit();
    editor.form.patchValue({ projectName: 'Draft product' });
    editor.form.get('groupMemberRows').at(0).patchValue({ firstNamePostDoc: 'Élodie', positionPostDoc: 'Other',
      positionPostDocOther: 'Clinical fellow', emailPostDoc: 'person+pilot@example.org' });
    editor.form5.get('fundingOverviewRows').at(0).patchValue({ fundingOverview: ['UKRI'],
      schemeOverview: 'Other (please specify)', schemeOverviewOther: 'Pilot scheme', aimsOverview: 'Test a diagnostic' });
    editor.saveAsDraft();
    expect(saved.data.projectName).toBe('Draft product');
    expect(saved.data.groupMemberRows[0].positionPostDoc).toBe('Clinical fellow');
    expect(editor.hasUnsavedChanges).toBeFalse();
    expect(editor.prepareSave()).toBeFalse();
    editor.ngOnDestroy();
    const resumed = build({ url: '/createProject?draft=draft-id', parseUrl: () => ({ queryParams: { draft: 'draft-id' } }) });
    resumed.ngOnInit();
    expect(resumed.form.get('projectName').value).toBe('Draft product');
    expect(resumed.form.get('groupMemberRows').at(0).get('positionPostDocOther').value).toBe('Clinical fellow');
    expect(resumed.form5.get('fundingOverviewRows').at(0).get('aimsOverview').value).toBe('Test a diagnostic');
    expect(resumed.hasUnsavedChanges).toBeFalse();
    resumed.ngOnDestroy();
  });

  it('creates with isolated collaborators', () => {
    const dateAdapter = jasmine.createSpyObj('DateAdapter', ['setLocale']);
    const component = new CreateProjectComponent(
      new FormBuilder(), {} as any, {} as any,
      { getUser: () => ({ id: 1, roles: ['ROLE_USER'] }) } as any,
      {} as any, dateAdapter, {} as any
    );
    expect(component).toBeTruthy();
    expect(dateAdapter.setLocale).toHaveBeenCalledWith('en-de');
  });
  it('waits for a successful create before displaying the done step', () => {
    const result = new Subject<any>();
    const service = jasmine.createSpyObj('CreateProjectService', ['saveDraft', 'publishDraft']);
    service.saveDraft.and.returnValue(of({ id: 'draft', revision: 1 }));
    service.publishDraft.and.returnValue(result);
    const notices = jasmine.createSpyObj('NotificationService', ['success', 'error']);
    const component = new CreateProjectComponent(new FormBuilder(), { detectChanges: () => {} } as any, notices,
      { getUser: () => ({ id: 1 }) } as any, service,
      { setLocale: () => {} } as any, {} as any);
    const stepper = jasmine.createSpyObj('MatStepper', ['next']);
    component.stepper = stepper;
    component.AddToProjectUpdate = { projectName: 'Draft' } as any;
    spyOn(component, 'prepareSave').and.returnValue(true); // Isolate the delayed request boundary.
    component.storeData();
    component.storeData();
    expect(service.publishDraft).toHaveBeenCalledTimes(1);
    expect(stepper.next).not.toHaveBeenCalled();
    result.next({ projectId: 'uuid', versionNumber: 1 });
    expect(stepper.next).toHaveBeenCalledTimes(1);
    expect(component.isSaving).toBeFalse();
  });
  it('keeps a failed create draft and never displays success', () => {
    const result = new Subject<any>();
    const service = { saveDraft: () => of({ id: 'draft', revision: 1 }), publishDraft: () => result };
    const notices = jasmine.createSpyObj('NotificationService', ['success', 'error']);
    const component = new CreateProjectComponent(new FormBuilder(), {} as any, notices,
      { getUser: () => ({ id: 1 }) } as any, service as any,
      { setLocale: () => {} } as any, {} as any);
    const draft = { projectName: 'Retained draft' } as any;
    component.AddToProjectUpdate = draft;
    spyOn(component, 'prepareSave').and.returnValue(true);
    component.stepper = jasmine.createSpyObj('MatStepper', ['next']);
    component.storeData();
    result.error({ status: 400 });
    expect(component.AddToProjectUpdate).toBe(draft);
    expect(component.stepper!.next).not.toHaveBeenCalled();
    expect(notices.success).not.toHaveBeenCalled();
    expect(component.isSaving).toBeFalse();
  });

  it('refreshes review and saves current fields rather than a previous review snapshot', () => {
    const result = new Subject<any>();
    const createProject = jasmine.createSpy().and.returnValue(result);
    const component = new CreateProjectComponent(new FormBuilder(), { detectChanges: () => {} } as any,
      jasmine.createSpyObj('Notice', ['success', 'error']), { getUser: () => ({ id: 1 }) } as any,
      { saveDraft: createProject, publishDraft: () => result } as any, { setLocale: () => {} } as any, {} as any);
    component.ngOnInit();
    component.form1.get('collaborationRows').at(0).get('collaboration').setValue('None');
    component.form.patchValue({ firstNamePI: 'Synthetic', lastNamePI: 'Researcher', emailPI: 'person@example.test', departmentPI: 'Lab', crsidPI: 'sr123' });
    component.form3.patchValue({ modality: ['Diagnostic'], areaOfExpertise: ['Cancer'] });
    component.form5.get('fundingOverviewRows').at(0).patchValue({ fundingOverview: ['NIHR'], schemeOverview: 'i4i Connect' });
    component.form.patchValue({ projectName: 'Old review', otherInforPI: 'Old optional text' });
    component.onStepChanged(6);
    expect(component.AddToProjectUpdate.projectName).toBe('Old review');
    component.form.patchValue({ projectName: 'Current entry', otherInforPI: '' });
    component.storeData();
    expect(createProject).toHaveBeenCalledWith(jasmine.objectContaining({ projectName: 'Current entry', otherInforPI: '' }), undefined, jasmine.any(String));
    expect(component.isSaving).toBeTrue();
    component.storeData();
    expect(createProject).toHaveBeenCalledTimes(1);
    result.error({ status: 400 });
    expect(component.isSaving).toBeFalse();
    expect(component.form.value.projectName).toBe('Current entry');
    component.form.get('projectName').setValidators(Validators.required);
    component.form.get('projectName').setValue('');
    component.storeData();
    expect(createProject).toHaveBeenCalledTimes(1);
    expect(component.form.get('projectName').touched).toBeTrue();
  });
});

@Component({ template: `
  <p role="status">{{editor.isSaving ? 'Saving project. Editing is paused.' : ''}}</p>
  <div [attr.inert]="editor.isSaving ? '' : null" [attr.aria-busy]="editor.isSaving">
  <mat-stepper linear #steps
    (selectionChange)="$event.selectedIndex < steps.steps.length - 1 && editor.beginDraft()">
    <mat-step label="Overview" [completed]="editor.saveSucceeded">Draft</mat-step>
    <mat-step label="Done">Saved</mat-step>
  </mat-stepper></div>` })
class CreateCompletionHost {
  @ViewChild(MatStepper) stepper!: MatStepper;
  editor!: CreateProjectComponent;
}

@Component({ template: `
  <mat-stepper linear #steps>
    <mat-step label="Team" [stepControl]="validation.stepControls[0]">
      <input aria-label="PI email" [formControl]="email">
    </mat-step>
    <mat-step label="Funding" [stepControl]="validation.stepControls[1]">Funding</mat-step>
    <mat-step label="Scope" [stepControl]="validation.stepControls[2]">Scope</mat-step>
  </mat-stepper>` })
class FormatNavigationHost {
  @ViewChild(MatStepper) stepper!: MatStepper;
  email = new FormControl('');
  validation = installProjectValidation({
    main: new FormGroup({ emailPI: this.email, projectName: new FormControl('') }),
    primaryFunding: new FormGroup({}), scope: new FormGroup({}), contacts: new FormGroup({}),
    outputs: new FormGroup({}), otr: new FormGroup({}),
  });
  ngOnDestroy(): void { this.validation.destroy(); }
}

describe('Project Material format navigation', () => {
  it('allows incomplete fields but blocks later headers until an invalid email is corrected', () => {
    TestBed.configureTestingModule({ declarations: [FormatNavigationHost],
      imports: [MatStepperModule, ReactiveFormsModule, NoopAnimationsModule] });
    const fixture = TestBed.createComponent(FormatNavigationHost);
    fixture.detectChanges();
    const host = fixture.componentInstance;
    const header = (index: number) => {
      (fixture.nativeElement.querySelectorAll('mat-step-header')[index] as HTMLElement).click();
      fixture.detectChanges();
    };
    header(1);
    expect(host.stepper.selectedIndex).toBe(1);
    header(0);
    host.email.setValue('invalid-email');
    fixture.detectChanges();
    header(2);
    expect(host.stepper.selectedIndex).toBe(0);
    host.email.setValue('person@example.org');
    fixture.detectChanges();
    header(1);
    expect(host.stepper.selectedIndex).toBe(1);
    fixture.destroy();
  });
});

describe('Create project Material completion boundary', () => {
  it('blocks header bypass before/during/after a failed save and resets for repeat creation', () => {
    TestBed.configureTestingModule({ declarations: [CreateCompletionHost],
      imports: [MatStepperModule, NoopAnimationsModule] });
    const fixture = TestBed.createComponent(CreateCompletionHost);
    let response = new Subject<any>();
    const editor = new CreateProjectComponent(new FormBuilder(),
      { detectChanges: () => fixture.detectChanges() } as any,
      jasmine.createSpyObj('Notice', ['success', 'error']),
      { getUser: () => ({ id: 1 }) } as any,
      { saveDraft: () => of({ id: 'draft', revision: 1 }), publishDraft: () => response } as any, { setLocale: () => {} } as any, {} as any);
    fixture.componentInstance.editor = editor;
    spyOn(editor, 'prepareSave').and.returnValue(true); // This host isolates Material completion behavior.
    fixture.detectChanges();
    editor.stepper = fixture.componentInstance.stepper;
    const clickDone = () => {
      (fixture.nativeElement.querySelectorAll('mat-step-header')[1] as HTMLElement).click();
      fixture.detectChanges();
    };
    editor.AddToProjectUpdate = { projectName: 'First draft' } as any;
    clickDone();
    expect(editor.stepper.selectedIndex).toBe(0);
    editor.storeData();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('div').hasAttribute('inert')).toBeTrue();
    expect(fixture.nativeElement.querySelector('[role="status"]').textContent).toContain('Saving project');
    clickDone();
    expect(editor.stepper.selectedIndex).toBe(0);
    response.error({ status: 400 });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('div').hasAttribute('inert')).toBeFalse();
    clickDone();
    expect(editor.stepper.selectedIndex).toBe(0);
    response = new Subject<any>();
    editor.storeData();
    response.next({ projectId: 'first', versionNumber: 1 });
    fixture.detectChanges();
    expect(editor.stepper.selectedIndex).toBe(1);
    editor.stepper.previous();
    fixture.detectChanges();
    expect(editor.saveSucceeded).toBeFalse();
    clickDone();
    expect(editor.stepper.selectedIndex).toBe(0);
    editor.AddToProjectUpdate = { projectName: 'Second draft' } as any;
    response = new Subject<any>();
    editor.storeData();
    response.next({ projectId: 'second', versionNumber: 1 });
    fixture.detectChanges();
    expect(editor.stepper.selectedIndex).toBe(1);
  });
});
