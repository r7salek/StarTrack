import { Injectable } from '@angular/core';
import { NotificationService } from '../../services/notification.service';
import { UserService } from '../../services/user.service';
import { UserData } from '../../models/user';
import { HttpErrorResponse } from '@angular/common/http';

@Injectable({
  providedIn: 'root'
})
export class UM_HelperService {

  constructor(
    private userService: UserService,
    public notificationService: NotificationService
  ) {}
  public reject(email: string, onRejected: () => void): void {
    this.notificationService.confirmation(
      'Reject this account request? Sign-in will remain disabled and the account record will be retained.',
      () => {
        this.userService.deleteUser(email).subscribe({
          next: () => {
            this.notificationService.success('Account request rejected.');
            onRejected();
          },
          error: () => {
            this.notificationService.error('The account request could not be rejected. Please try again.');
          },
        });
      },
      'Reject account request'
    );
  }
  public deactivate(email: string) {
    this.notificationService.confirmation(
      //Confirmation box before delete the record
      'Deactivate this account? Access will be removed while historical attribution is retained.',
      () => {
        this.userService.deactivateUser(email).subscribe(
          () => {
            this.notificationService.success('Account deactivated. Project history retained.');
            window.location.reload();
          },
          (error: HttpErrorResponse) => {
            this.notificationService.error('Unable to change account access. Please try again.');
          }
        );
      },
      'Deactivate account'
    );
  }
  // Updating the user role
  public onUpdateUser(email: string): void {
    this.userService.activateUser(email).subscribe(
      (response: UserData) => {
        // Success notification
        this.notificationService.success('Access Granted successfully');
        window.location.reload();
      },
      (error: HttpErrorResponse) => {
        this.notificationService.error('Unable to change account access. Please try again.');
      }
    );
  }
}
