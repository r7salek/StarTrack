import { newProjectResponse } from '../models/projectUpdate';
import { OTHER_SCOPE } from '../services/project-scope-options';

export type ProjectSort = 'projectName' | 'pi' | 'departmentPI' | 'status';
export const PROJECT_SCOPE_FIELDS = [
  { key: 'modality', label: 'Modality' },
  { key: 'areaOfExpertise', label: 'Research field' },
  { key: 'readiness', label: 'TRL readiness' },
] as const;
export type ProjectScopeField = typeof PROJECT_SCOPE_FIELDS[number]['key'];

export function scopeValues(project: newProjectResponse, field: ProjectScopeField): string[] {
  if (field === 'readiness') {
    const readiness = project.readiness?.trim();
    return readiness ? [readiness] : [];
  }
  const selections = projectSelections(project[field]);
  const other = (field === 'modality' ? project.modalityOther : project.areaOfExpertiseOther)?.trim();
  return [...new Set(selections.map(selection =>
    selection === OTHER_SCOPE && other ? 'Other: ' + other : selection))];
}

export function scopeFilterValues(project: newProjectResponse, field: ProjectScopeField): string[] {
  const values = scopeValues(project, field);
  if (!values.length) return [''];
  // Custom entries match both their individual label and the collective Other option.
  if (field !== 'readiness' && values.some(value => value.startsWith('Other: ')) && !values.includes(OTHER_SCOPE)) {
    values.push(OTHER_SCOPE);
  }
  return values;
}

export function projectSelections(value: string | string[] | null | undefined): string[] {
  const selections = Array.isArray(value) ? value : (value ?? '').split(',').map(item =>
    item.trim().replace(/^\[|\]$/g, ''));
  return selections.map(selection => selection.trim()).filter(selection => selection && selection !== 'null');
}
export const PROJECT_STATUSES = [
  { key: 'SUBMITTED', label: 'Submitted' },
  { key: 'ACCEPTED', label: 'Accepted' },
  { key: 'REJECTED', label: 'Rejected' },
  { key: 'CLOSED', label: 'Closed' },
  { key: 'NOT_RECORDED', label: 'Not recorded' },
  { key: 'OTHER', label: 'Other' },
];

export function statusKey(project: newProjectResponse): string {
  const status = project.applyValue?.trim().toUpperCase();
  if (!status) return 'NOT_RECORDED';
  return PROJECT_STATUSES.slice(0, 4).some(item => item.key === status) ? status : 'OTHER';
}

export function statusLabel(project: newProjectResponse): string {
  const key = statusKey(project);
  return key === 'OTHER' ? `Other: ${project.applyValue}`
    : PROJECT_STATUSES.find(item => item.key === key)!.label;
}

export function piName(project: newProjectResponse): string {
  return [project.firstNamePI, project.lastNamePI].filter(Boolean).join(' ');
}

export function latestProjectVersions(rows: newProjectResponse[]): newProjectResponse[] {
  const latest = new Map<string, newProjectResponse>();
  for (const row of rows) {
    const existing = latest.get(row.projectId);
    if (!existing || row.versionNumber > existing.versionNumber) latest.set(row.projectId, row);
  }
  return Array.from(latest.values());
}

export function latestActiveProjects(rows: newProjectResponse[]): newProjectResponse[] {
  return latestProjectVersions(rows).filter(row => !row.archived);
}

export function searchProjects(rows: newProjectResponse[], query: string): newProjectResponse[] {
  const term = query.trim().toLowerCase();
  return rows.filter(row => [row.projectName, piName(row), row.departmentPI]
    .some(value => (value || '').toLowerCase().includes(term)));
}

export function sortProjects(rows: newProjectResponse[], field: ProjectSort, ascending: boolean): newProjectResponse[] {
  const value = (row: newProjectResponse) => field === 'pi' ? piName(row)
    : field === 'status' ? statusLabel(row) : row[field] || '';
  return [...rows].sort((a, b) => (ascending ? 1 : -1) * value(a).localeCompare(value(b)));
}
