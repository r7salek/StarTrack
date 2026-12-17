import { ROLE_LABELS } from '../../models/role';
import { Component, OnInit } from '@angular/core';
import { TokenStorageService } from '../login/_services/token-storage.service';

@Component({
  selector: 'app-profile',
  templateUrl: './profile.component.html',
  styleUrls: ['./profile.component.scss']
})
export class ProfileComponent implements OnInit {

  readonly roleLabels = ROLE_LABELS;
  currentUser: any;

  constructor(private token: TokenStorageService) { }

  ngOnInit(): void {
    this.currentUser = this.token.getUser();
  }
}
