import { TestBed } from '@angular/core/testing';
import { ThemeService } from './theme.service';

describe('ThemeService', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    TestBed.configureTestingModule({});
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('defaults to system and persists explicit choices separately from auth', () => {
    const service = TestBed.inject(ThemeService);
    expect(service.mode()).toBe('system');

    service.setMode('dark');
    expect(service.mode()).toBe('dark');
    expect(service.resolved()).toBe('dark');
    expect(localStorage.getItem('revisia.theme')).toBe('dark');
    expect(localStorage.getItem('revisia.session')).toBeNull();
  });

  it('toggle flips between light and dark', () => {
    const service = TestBed.inject(ThemeService);
    service.setMode('light');
    service.toggle();
    expect(service.resolved()).toBe('dark');
    service.toggle();
    expect(service.resolved()).toBe('light');
  });
});
