import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { TransitionOverlayComponent } from './components/transition-overlay/transition-overlay.component';
import { AchievementToastComponent } from './components/achievements/achievement-toast/achievement-toast.component';

@Component({
	selector: 'app-root',
	templateUrl: './app.html',
	styleUrls: ['./app.scss'],
	imports: [RouterOutlet, TransitionOverlayComponent, AchievementToastComponent],
})
export class App {}