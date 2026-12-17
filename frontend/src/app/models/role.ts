//Get the user role information
export const ROLE_LABELS: Readonly<Record<string, string>> = {
  ROLE_USER: 'OTR User',
  ROLE_REVIEWER: 'OTR Reviewer',
  ROLE_ADMIN: 'Administrator',
};

export interface Role {
  id:number;
  name: string;
}
