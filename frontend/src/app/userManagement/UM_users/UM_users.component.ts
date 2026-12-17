import { TokenStorageService } from '../../core/login/_services/token-storage.service';
import { ROLE_LABELS } from '../../models/role';
import { UM_HelperService } from './../helper_services/UM_Helper.service';
import { Component, OnInit, ViewChild } from '@angular/core';
import { MatDialog, MatDialogConfig, MatDialogRef } from '@angular/material/dialog';
import { MatPaginator } from '@angular/material/paginator';
import { MatSort } from '@angular/material/sort';
import { MatTableDataSource } from '@angular/material/table';
import { UserData, User } from '../../models/user';
import { UserService } from '../../services/user.service';
import { NotificationService } from '../../services/notification.service';
import { HttpErrorResponse } from '@angular/common/http';
import { UpdateUserComponent } from '../UpdateUser/UpdateUser.component';

@Component({
  selector: 'app-UM_users',
  templateUrl: './UM_users.component.html',
  styleUrls: ['./UM_users.component.scss']
})
export class UM_usersComponent implements OnInit {
  readonly roleLabels = ROLE_LABELS;
  isLoading = false;
  error = '';

  userData: UserData[] = []; // Defining data array
  public editUser!: User;
  userUpdateRoleDialogRef: MatDialogRef<UpdateUserComponent> | undefined;
  // Defining the columns for table
  public displayedColumns2: string[] = [
    'firstName',
    'lastName',
    'email',
    'createdDate',
    'modifiedDate',
    'role',
    'update',
    'deleteUser',
  ];
  // Defining Datasource , pagination and sorting
  public dataSource2 = new MatTableDataSource<UserData>();
  @ViewChild('TableTwoPaginator', { static: true })
  tableTwoPaginator!: MatPaginator;
  @ViewChild('TableTwoSort', { static: true }) tableTwoSort!: MatSort;
  @ViewChild(MatSort, { static: true }) sort!: MatSort;
  userToUpdate = {
    enabled: '',
  };
  constructor(
    private userService: UserService, // Service responsible for API data from database
    public notificationService: NotificationService, // Service contains logic of notification
    private dialog: MatDialog, // Dialog box
    public um_HelperService: UM_HelperService,
    private session?: TokenStorageService
  ) {}

  ngOnInit() {
    this.getUserData();
    this.dataSource2.paginator = this.tableTwoPaginator;
    this.dataSource2.sort = this.tableTwoSort;
  }
  // Getting all the user from database
  getUserData() {
    this.isLoading = true;
    this.error = '';
    this.userService.getUserData().subscribe(
      (res1) => {
        this.isLoading = false;
        if (!!res1) {
          this.dataSource2.data = res1.filter((res) => res.enabled === true);
        }
      },
      (error: HttpErrorResponse) => {
        this.isLoading = false;
        this.error = 'Accounts could not be loaded. Please try again.';
      }
    );
  }
  // Filtering data from table
  applyFilter2(event: Event) {
    const filterValue = (event.target as HTMLInputElement).value;
    this.dataSource2.filter = filterValue.trim().toLowerCase();
  }
  isSelf(row: UserData): boolean {
    return String(row.id) === String(this.session?.getUser()?.id);
  }

  onEdit(row: UserData) {
    if (this.isSelf(row)) return;
    this.userService.populateForm(row);
    const dialogConfig = new MatDialogConfig();
    dialogConfig.disableClose = true;
    dialogConfig.autoFocus = true;
    dialogConfig.width = '560px';
    dialogConfig.maxWidth = 'calc(100vw - 32px)';
    this.dialog.open(UpdateUserComponent, dialogConfig).afterClosed().subscribe((saved) => { if (saved) this.getUserData(); });
  }

}
