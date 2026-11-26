import { DeadZoneUIApp } from './app';

export { DeadZoneUIApp };

export function mountApp(container: HTMLElement): DeadZoneUIApp {
  const app = new DeadZoneUIApp(container);
  void app.init();
  return app;
}
