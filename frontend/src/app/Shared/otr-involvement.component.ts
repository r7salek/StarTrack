import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';
import { FormArray, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { createOtrRow, meaningfulOtr, OTR_FUNDING_SOURCES, OTR_ROLES, otrAllocationTotal, otrFundingLabel, otrMoney, otrRoleLabels } from '../services/otr-involvement';

@Component({
  selector: 'st-otr-involvement', standalone: true,
  imports: [CommonModule, ReactiveFormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatSelectModule],
  templateUrl: './otr-involvement.component.html', styleUrls: ['./otr-involvement.component.scss'],
})
export class OtrInvolvementComponent {
  @Input() rows?: FormArray;
  @Input() records: Record<string, unknown>[] = [];
  @Input() readOnly = false;
  @Input() disabled = false;
  readonly roles = OTR_ROLES;
  readonly sources = OTR_FUNDING_SOURCES;
  get values(): Record<string, unknown>[] { return this.rows?.getRawValue() ?? this.records; }
  get visibleRecords() { return this.values.filter(meaningfulOtr); }
  get total() { return otrAllocationTotal(this.values); }
  roleLabels = otrRoleLabels;
  sourceLabel = otrFundingLabel;
  money = otrMoney;
  group(row: unknown): FormGroup { return row as FormGroup; }
  add(): void {
    if (!this.rows || this.disabled) return;
    this.rows.push(createOtrRow());
    this.rows.markAsDirty();
  }
  remove(index: number): void {
    if (!this.rows || this.disabled) return;
    this.rows.removeAt(index);
    this.rows.markAsDirty();
  }
}
