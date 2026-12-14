import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';
import { FormArray, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { KNOWLEDGE_OUTPUT_TYPES, createKnowledgeOutputRow, formatOutputMoney, knowledgeOutputTotals, knowledgeOutputType, meaningfulOutput } from '../services/knowledge-outputs';

@Component({
  selector: 'st-knowledge-outputs', standalone: true,
  imports: [CommonModule, ReactiveFormsModule, MatButtonModule, MatIconModule],
  templateUrl: './knowledge-outputs.component.html', styleUrls: ['./knowledge-outputs.component.scss'],
})
export class KnowledgeOutputsComponent {
  @Input() rows?: FormArray;
  @Input() records: Record<string, unknown>[] = [];
  @Input() readOnly = false;
  @Input() disabled = false;
  choosing = false;
  readonly types = KNOWLEDGE_OUTPUT_TYPES;
  readonly groups = [...new Set(this.types.map(type => type.group))];
  get values(): Record<string, unknown>[] { return this.rows?.getRawValue() ?? this.records; }
  get totals() { return knowledgeOutputTotals(this.values); }
  get visibleRecords() { return this.values.filter(meaningfulOutput); }
  type = knowledgeOutputType;
  money = formatOutputMoney;
  group(row: unknown): FormGroup { return row as FormGroup; }
  add(id: string): void {
    if (!this.rows || this.disabled) return;
    this.rows.push(createKnowledgeOutputRow({ outputType: id }));
    this.rows.markAsDirty();
    this.choosing = false;
  }
  remove(index: number): void { if (!this.disabled) { this.rows?.removeAt(index); this.rows?.markAsDirty(); } }
}
