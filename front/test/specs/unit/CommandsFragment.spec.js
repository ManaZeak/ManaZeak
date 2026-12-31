import '../../utils/MzkFakeInfra.js';
import CommandsFragment from '../../../js/view/scene/menupage/admin/CommandsFragment.js';


describe('Admin library scan', () => {
  let fragment;
  let button;
  let previousMzk;

  beforeEach(() => {
    previousMzk = window.mzk;
    window.mzk = { kom: { get: jasmine.createSpy('get') } };
    const target = document.createElement('div');
    target.innerHTML = `
      <div class="commands-wrapper" data-request-error="Request unconfirmed">
        <button id="scan-library">Scan library</button>
        <button id="regen-thumbs"></button>
        <button id="regen-moods"></button>
        <button id="regen-moods-image"></button>
      </div>`;
    fragment = new CommandsFragment({ target });
    button = target.querySelector('#scan-library');
  });

  afterEach(() => {
    fragment.destroy();
    window.mzk = previousMzk;
    Notif.dismissAll();
  });

  it('displays the scan acknowledgement with the type returned by the server', async () => {
    mzk.kom.get.and.resolveTo({
      done: true,
      notifications: [{ type: 'success', title: 'Scan started', message: 'Scanning the library' }]
    });
    button.click();
    await Promise.resolve();
    expect(mzk.kom.get).toHaveBeenCalledOnceWith('/admin/library/scan/');
    const toast = document.querySelector('.notification-container .success');
    expect(toast.textContent).toContain('Scan started');
    expect(toast.textContent).toContain('Scanning the library');
  });

  it('displays an error when the request fails without a notification', async () => {
    mzk.kom.get.and.rejectWith(new TypeError('Network failure'));
    button.click();
    await Promise.resolve();
    expect(document.querySelector('.notification-container .error').textContent).toContain('Request unconfirmed');
  });
});
