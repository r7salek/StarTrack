import { UM_usersComponent } from './UM_users.component';

describe('UM_usersComponent', () => {
  it('creates without the removed password-reset column', () => {
    const component = new UM_usersComponent(
      {} as any, {} as any, {} as any, {} as any
    );
    expect(component).toBeTruthy();
    expect(component.displayedColumns2).not.toContain('resetPassword');
  });

  it('prevents administrators from editing their own role', () => {
    const dialog = jasmine.createSpyObj('dialog', ['open']);
    const component = new UM_usersComponent(
      {} as any, {} as any, dialog, {} as any, { getUser: () => ({ id: '1' }) } as any
    );
    component.onEdit({ id: 1 } as any);
    expect(dialog.open).not.toHaveBeenCalled();
    expect(component.isSelf({ id: 2 } as any)).toBeFalse();
  });
});
