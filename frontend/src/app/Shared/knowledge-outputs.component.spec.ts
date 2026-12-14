import { TestBed } from '@angular/core/testing';
import { FormArray, FormGroup } from '@angular/forms';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { KnowledgeOutputsComponent } from './knowledge-outputs.component';

describe('KnowledgeOutputsComponent', () => {
  it('adds and removes individual publications through the rendered controls', async () => {
    await TestBed.configureTestingModule({ imports: [KnowledgeOutputsComponent, NoopAnimationsModule] }).compileComponents();
    const fixture = TestBed.createComponent(KnowledgeOutputsComponent);
    fixture.componentInstance.rows = new FormArray<FormGroup>([]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No knowledge outputs recorded yet');
    const buttons = () => Array.from(fixture.nativeElement.querySelectorAll('button')) as HTMLButtonElement[];
    buttons().find(button => button.textContent?.includes('Add output'))!.click();
    fixture.detectChanges();
    buttons().find(button => button.textContent?.trim() === 'Academic publication')!.click();
    fixture.detectChanges();
    buttons().find(button => button.textContent?.includes('Add another academic publication'))!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.totals[0].count).toBe(2);
    expect(fixture.nativeElement.querySelectorAll('input[formControlName="reference"]').length).toBe(2);
    buttons().find(button => button.textContent?.includes('Remove'))!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.totals[0].count).toBe(1);
  });
});
