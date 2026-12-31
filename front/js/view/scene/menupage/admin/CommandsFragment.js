class CommandsFragment {


  constructor(options) {
    this._target = options.target;
    this._refreshCB = options.refresh;

    this._evtIds = [];

    this._fillAttributes();
  }


  destroy() {
    Utils.clearAllEvents(this._evtIds);
    Utils.removeAllObjectKeys(this);
  }


  _fillAttributes() {
    const commands = this._target.querySelector('.commands-wrapper');
    const bindCommand = (selector, url) => {
      const button = commands.querySelector(selector);
      const notify = response => {
        const notification = response?.notifications?.[0];
        if (notification?.type && notification.message) {
          Notif.new(notification);
        } else {
          Notif.error({ title: button.textContent, message: commands.dataset.requestError });
        }
      };
      this._evtIds.push(Evts.addEvent('click', button, () => {
        mzk.kom.get(url).then(notify, notify);
      }));
    };

    bindCommand('#scan-library', '/admin/library/scan/');
    bindCommand('#regen-thumbs', '/admin/library/regenThumbs/');
    bindCommand('#regen-moods', '/admin/library/genMoods/');
    bindCommand('#regen-moods-image', '/admin/library/regenMoodImage/');
  }

}


export default CommandsFragment;
