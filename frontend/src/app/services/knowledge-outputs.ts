/// <reference lib="es2020.bigint" />
import { FormControl, FormGroup, ValidatorFn, Validators } from '@angular/forms';
import { OutputRowsResponse } from '../models/projectUpdate';

export interface KnowledgeOutputType {
  id: string;
  label: string;
  group: string;
  unit: 'record' | 'count' | 'money';
  title: string;
  reference: string;
  quantity?: string;
  organisation?: string;
  amount?: string;
  statuses?: readonly string[];
  scopes?: readonly string[];
}

export const KNOWLEDGE_OUTPUT_TYPES: readonly KnowledgeOutputType[] = [
  { id: 'academic-publication', label: 'Academic publication', group: 'Publications and innovation', unit: 'record', title: 'Publication title', reference: 'DOI or publication reference' },
  { id: 'other-publication', label: 'Other publication', group: 'Publications and innovation', unit: 'record', title: 'Publication title', reference: 'ISBN, report number or reference' },
  { id: 'patent', label: 'Patent', group: 'Publications and innovation', unit: 'record', title: 'Patent title', reference: 'Application or patent number', statuses: ['Filed', 'Granted'] },
  { id: 'prototype', label: 'Prototype or pilot', group: 'Publications and innovation', unit: 'record', title: 'Prototype or pilot name', reference: 'Reference' },
  { id: 'product', label: 'Product, process or technique', group: 'Publications and innovation', unit: 'record', title: 'Product, process or technique name', reference: 'Reference' },
  { id: 'licence', label: 'Licensing agreement', group: 'Commercialisation', unit: 'record', title: 'Agreement title', reference: 'Agreement reference', organisation: 'Licensee', amount: 'Agreement value, GBP' },
  { id: 'spinout', label: 'Spinout company', group: 'Commercialisation', unit: 'record', title: 'Company name', reference: 'Company registration number' },
  { id: 'commercial-investment', label: 'Commercialisation investment', group: 'Commercialisation', unit: 'money', title: 'Investment description', reference: 'Investment reference', organisation: 'Investor', amount: 'Investment amount, GBP' },
  { id: 'other-income', label: 'Other income', group: 'Commercialisation', unit: 'money', title: 'Income description', reference: 'Contract or income reference', organisation: 'Income source', amount: 'Income amount, GBP' },
  { id: 'commercial-rd', label: 'Additional commercial R&D investment', group: 'Commercialisation', unit: 'money', title: 'Investment description', reference: 'Investment reference', organisation: 'Investing organisation', amount: 'Investment amount, GBP' },
  { id: 'policy', label: 'Policy influence', group: 'Policy and partnerships', unit: 'record', title: 'Policy influence title', reference: 'Policy document reference', scopes: ['Internal', 'Local or regional', 'National', 'International'] },
  { id: 'partnership', label: 'Continuing collaborative proposal', group: 'Policy and partnerships', unit: 'record', title: 'Proposal title', reference: 'Proposal reference', organisation: 'Partner organisation' },
  { id: 'new-partner', label: 'New partner', group: 'Policy and partnerships', unit: 'record', title: 'Partnership title', reference: 'Proposal reference', organisation: 'Partner organisation' },
  { id: 'event', label: 'Knowledge exchange event', group: 'Activities and people', unit: 'count', title: 'Event or activity name', reference: 'Event reference', quantity: 'Number of events' },
  { id: 'public-engagement', label: 'Public engagement activity', group: 'Activities and people', unit: 'count', title: 'Activity name', reference: 'Activity reference', quantity: 'Number of activities' },
  { id: 'training', label: 'People trained', group: 'Activities and people', unit: 'count', title: 'Training activity name', reference: 'Training reference', quantity: 'Number of people trained' },
  { id: 'event-attendees', label: 'Event attendees', group: 'Activities and people', unit: 'count', title: 'Event name', reference: 'Event reference', quantity: 'Number of attendees recorded for this event' },
  { id: 'staff', label: 'Staff involved in delivery', group: 'Activities and people', unit: 'count', title: 'Activity name', reference: 'Activity reference', quantity: 'Number of staff involved' },
  { id: 'other', label: 'Other output', group: 'Other', unit: 'record', title: 'Output title', reference: 'Reference' },
];

export function knowledgeOutputType(id: unknown): KnowledgeOutputType | undefined {
  return KNOWLEDGE_OUTPUT_TYPES.find(type => type.id === id);
}

const optionalUrl: ValidatorFn = control => {
  if (!control.value) return null;
  try { const url = new URL(control.value); return ['http:', 'https:'].includes(url.protocol) && !!url.hostname && !url.username && !url.password && !/\s/.test(control.value) ? null : { url: true }; }
  catch { return { url: true }; }
};
const optionalMoney: ValidatorFn = control => control.value == null || control.value === '' ||
  (/^\d{1,17}(?:\.\d{1,2})?$/.test(String(control.value))) ? null : { money: true };
const optionalDate: ValidatorFn = control => {
  if (!control.value) return null;
  const value = String(control.value);
  const parsed = new Date(value);
  return /^\d{4}-\d{2}-\d{2}$/.test(value) && Number.isFinite(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value ? null : { date: true };
};

export function createKnowledgeOutputRow(value: Record<string, unknown> = {}): FormGroup {
  const type = knowledgeOutputType(value['outputType']);
  const group = new FormGroup({
    output: new FormControl(value['output'] ?? type?.label ?? ''),
    confirmation: new FormControl(value['confirmation'] ?? ''),
    outputQuantity: new FormControl(value['outputQuantity'] ?? (type?.unit === 'record' ? 1 : null)),
    output_description: new FormControl(value['output_description'] ?? ''),
    outputType: new FormControl(value['outputType'] ?? null),
    title: new FormControl(value['title'] ?? '', type ? [Validators.required, Validators.pattern(/\S/)] : []),
    reference: new FormControl(value['reference'] ?? '', Validators.maxLength(255)),
    outputDate: new FormControl(value['outputDate'] ?? '', optionalDate),
    link: new FormControl(value['link'] ?? '', optionalUrl),
    organisation: new FormControl(value['organisation'] ?? '', Validators.maxLength(255)),
    status: new FormControl(value['status'] ?? '', type?.statuses ? Validators.required : []),
    scope: new FormControl(value['scope'] ?? '', type?.scopes ? Validators.required : []),
    amount: new FormControl(value['amount'] ?? null, type?.unit === 'money' ? [optionalMoney, Validators.required] : optionalMoney),
    currency: new FormControl(value['currency'] ?? 'GBP'),
  });
  if (type?.unit === 'count') group.get('outputQuantity')?.addValidators(Validators.required);
  return group;
}

export function meaningfulOutput(value: Record<string, unknown> | OutputRowsResponse): boolean {
  return !!value['outputType'] || (value['outputQuantity'] != null && value['outputQuantity'] !== '') ||
    !!value['output_description'] || !!value['confirmation'];
}

export function serializeKnowledgeOutputs(values: Record<string, unknown>[]): OutputRowsResponse[] {
  return values.filter(meaningfulOutput).map(value => {
    const type = knowledgeOutputType(value['outputType']);
    const base = { output: String(value['output'] ?? ''), confirmation: String(value['confirmation'] ?? ''),
      outputQuantity: value['outputQuantity'] == null || value['outputQuantity'] === '' ? null : Number(value['outputQuantity']),
      output_description: String(value['output_description'] ?? '') };
    if (!type) return base;
    return { ...base, outputQuantity: type.unit === 'record' ? 1 : base.outputQuantity, outputType: type.id,
      title: String(value['title'] ?? ''), reference: String(value['reference'] ?? ''),
      outputDate: value['outputDate'] ? String(value['outputDate']) : null,
      link: String(value['link'] ?? ''), organisation: String(value['organisation'] ?? ''),
      status: String(value['status'] ?? ''), scope: String(value['scope'] ?? ''),
      amount: value['amount'] == null || value['amount'] === '' ? null : String(value['amount']), currency: 'GBP' };
  });
}

export function formatOutputMoney(value: unknown): string {
  const parts = String(value).split('.');
  return '£' + parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',') + '.' + (parts[1] ?? '').padEnd(2, '0');
}

function moneyCents(value: unknown): bigint | null {
  if (!/^\d+(?:\.\d{1,2})?$/.test(String(value))) return null;
  const parts = String(value).split('.');
  return BigInt(parts[0]) * BigInt(100) + BigInt((parts[1] ?? '').padEnd(2, '0'));
}

export function knowledgeOutputTotals(values: (Record<string, unknown> | OutputRowsResponse)[]): { label: string; count: number | null; amount: string | null }[] {
  const totals = new Map<string, { label: string; count: number | null; amount: string | null }>();
  for (const row of values.filter(meaningfulOutput)) {
    const type = knowledgeOutputType(row['outputType']);
    const label = type?.label ?? String(row['output'] || 'Historical output');
    const key = type?.id ?? `legacy:${label}`;
    const total = totals.get(key) ?? { label: type ? label : `${label} (historical aggregate)`, count: null, amount: null };
    if (type?.unit === 'record') total.count = (total.count ?? 0) + 1;
    else if (type?.unit !== 'money' && row['outputQuantity'] != null && row['outputQuantity'] !== '') total.count = (total.count ?? 0) + Number(row['outputQuantity']);
    if (type?.amount && row['amount'] != null && row['amount'] !== '') {
      const cents = moneyCents(row['amount']);
      if (cents !== null) {
        const sum = (total.amount ? moneyCents(total.amount) ?? BigInt(0) : BigInt(0)) + cents;
        total.amount = `${sum / BigInt(100)}.${String(sum % BigInt(100)).padStart(2, '0')}`;
      }
    }
    totals.set(key, total);
  }
  return [...totals.values()];
}
