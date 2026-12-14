import { createKnowledgeOutputRow, knowledgeOutputTotals, serializeKnowledgeOutputs } from './knowledge-outputs';

describe('Knowledge outputs', () => {
  it('records two separate publications and derives their count', () => {
    const first = createKnowledgeOutputRow({ outputType: 'academic-publication', title: 'First publication', reference: '10.1234/first' });
    const second = createKnowledgeOutputRow({ outputType: 'academic-publication', title: 'Second publication', reference: '10.1234/second' });
    const payload = serializeKnowledgeOutputs([first.value, second.value]);
    expect(payload.map(row => row['outputQuantity'])).toEqual([1, 1]);
    expect(payload.map(row => row['reference'])).toEqual(['10.1234/first', '10.1234/second']);
    expect(knowledgeOutputTotals(payload)[0].count).toBe(2);
    expect(knowledgeOutputTotals(payload.slice(1))[0].count).toBe(1);
  });

  it('restores individual fields and validators when resuming', () => {
    const saved = { outputType: 'patent', title: 'Sensor patent', status: 'Granted', reference: 'GB123', outputDate: '2026-10-02', outputQuantity: 1 };
    const form = createKnowledgeOutputRow(saved);
    expect(form.valid).toBeTrue();
    expect(serializeKnowledgeOutputs([form.value])[0]).toEqual(jasmine.objectContaining(saved));
    form.get('status')!.setValue('');
    expect(form.invalid).toBeTrue();
  });

  it('preserves historical aggregate quantities without inventing publications', () => {
    const legacy = createKnowledgeOutputRow({ output: 'Academic journal publications', outputQuantity: 2, output_description: 'Earlier summary' });
    const payload = serializeKnowledgeOutputs([legacy.value]);
    expect(payload.length).toBe(1);
    expect(payload[0]).toEqual({ output: 'Academic journal publications', confirmation: '', outputQuantity: 2, output_description: 'Earlier summary' });
    expect(knowledgeOutputTotals(payload)[0].count).toBe(2);
    expect(knowledgeOutputTotals(payload)[0].label).toContain('historical aggregate');
  });

  it('omits empty historical default rows but retains a recorded zero', () => {
    expect(serializeKnowledgeOutputs([createKnowledgeOutputRow({ output: 'Unused default' }).value])).toEqual([]);
    expect(serializeKnowledgeOutputs([createKnowledgeOutputRow({ output: 'Confirmed none', outputQuantity: 0 }).value]).length).toBe(1);
  });

  it('uses money instead of quantity for financial outcomes', () => {
    const row = createKnowledgeOutputRow({ outputType: 'commercial-investment', title: 'Seed funding', amount: '1200.25' });
    expect(row.valid).toBeTrue();
    expect(serializeKnowledgeOutputs([row.value])[0]['outputQuantity']).toBeNull();
    expect(knowledgeOutputTotals([row.value])[0].amount).toBe('1200.25');
    for (const invalid of ['-0.01', '1.001', '100000000000000000']) {
      row.get('amount')!.setValue(invalid);
      expect(row.get('amount')!.invalid).toBeTrue();
    }
  });

  it('totals decimal amounts without losing pennies or large values', () => {
    expect(knowledgeOutputTotals([{ outputType: 'commercial-investment', amount: '99999999999999999.98' },
      { outputType: 'commercial-investment', amount: '0.01' }])[0].amount).toBe('99999999999999999.99');
    expect(knowledgeOutputTotals([{ outputType: 'other-income', amount: '0.10' },
      { outputType: 'other-income', amount: '0.20' }])[0].amount).toBe('0.30');
  });

  it('rejects invalid evidence links and dates', () => {
    const row = createKnowledgeOutputRow({ outputType: 'academic-publication', title: 'Example' });
    for (const link of ['javascript:alert(1)', 'relative/path', 'https://user:secret@example.org', 'not a url']) {
      row.get('link')!.setValue(link);
      expect(row.get('link')!.invalid).toBeTrue();
    }
    row.get('link')!.setValue('https://doi.org/10.1234/example');
    expect(row.get('link')!.valid).toBeTrue();
    row.get('outputDate')!.setValue('2026-02-30');
    expect(row.get('outputDate')!.invalid).toBeTrue();
  });
});
