// Web Audio API Synthesizer Sound Engine for Rural Education Platform
// Works completely offline without needing any external audio assets!

class SoundEngine {
  constructor() {
    this.ctx = null;
    this.soundEnabled = localStorage.getItem('eduquest_sfx') !== 'false';
    this.musicEnabled = localStorage.getItem('eduquest_music') === 'true';
    this.bgmOscillator = null;
    this.bgmGain = null;
  }

  initContext() {
    if (!this.ctx) {
      const AudioContext = window.AudioContext || window.webkitAudioContext;
      if (AudioContext) {
        this.ctx = new AudioContext();
      }
    }
    if (this.ctx && this.ctx.state === 'suspended') {
      this.ctx.resume();
    }
  }

  playTone(freq, type = 'sine', duration = 0.15, gainVal = 0.2, delay = 0) {
    if (!this.soundEnabled) return;
    try {
      this.initContext();
      if (!this.ctx) return;

      const osc = this.ctx.createOscillator();
      const gain = this.ctx.createGain();

      osc.type = type;
      osc.frequency.setValueAtTime(freq, this.ctx.currentTime + delay);

      gain.gain.setValueAtTime(gainVal, this.ctx.currentTime + delay);
      gain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + delay + duration);

      osc.connect(gain);
      gain.connect(this.ctx.destination);

      osc.start(this.ctx.currentTime + delay);
      osc.stop(this.ctx.currentTime + delay + duration);
    } catch (e) {
      console.warn('Audio play error:', e);
    }
  }

  playClick() {
    this.playTone(800, 'triangle', 0.05, 0.15);
  }

  playCorrect() {
    if (!this.soundEnabled) return;
    this.playTone(523.25, 'sine', 0.12, 0.25, 0);       // C5
    this.playTone(659.25, 'sine', 0.12, 0.25, 0.08);    // E5
    this.playTone(783.99, 'sine', 0.2, 0.3, 0.16);      // G5
    this.playTone(1046.50, 'sine', 0.35, 0.35, 0.24);   // C6
  }

  playWrong() {
    if (!this.soundEnabled) return;
    this.playTone(220, 'sawtooth', 0.15, 0.2, 0);
    this.playTone(180, 'sawtooth', 0.25, 0.2, 0.12);
  }

  playPop() {
    if (!this.soundEnabled) return;
    try {
      this.initContext();
      if (!this.ctx) return;
      const osc = this.ctx.createOscillator();
      const gain = this.ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(450, this.ctx.currentTime);
      osc.frequency.exponentialRampToValueAtTime(900, this.ctx.currentTime + 0.08);
      gain.gain.setValueAtTime(0.3, this.ctx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.01, this.ctx.currentTime + 0.08);
      osc.connect(gain);
      gain.connect(this.ctx.destination);
      osc.start();
      osc.stop(this.ctx.currentTime + 0.08);
    } catch (e) {}
  }

  playCoin() {
    if (!this.soundEnabled) return;
    this.playTone(987.77, 'sine', 0.08, 0.2, 0);      // B5
    this.playTone(1318.51, 'sine', 0.25, 0.3, 0.06);   // E6
  }

  playLevelUp() {
    if (!this.soundEnabled) return;
    const notes = [440, 554.37, 659.25, 880];
    notes.forEach((f, i) => {
      this.playTone(f, 'triangle', 0.25, 0.3, i * 0.1);
    });
  }

  playStreak() {
    if (!this.soundEnabled) return;
    this.playTone(392, 'square', 0.1, 0.15, 0);
    this.playTone(523.25, 'triangle', 0.15, 0.25, 0.08);
    this.playTone(783.99, 'sine', 0.3, 0.35, 0.16);
  }

  toggleSound() {
    this.soundEnabled = !this.soundEnabled;
    localStorage.setItem('eduquest_sfx', this.soundEnabled ? 'true' : 'false');
    window.dispatchEvent(new Event('soundsettingschange'));
    return this.soundEnabled;
  }

  toggleMusic() {
    this.musicEnabled = !this.musicEnabled;
    localStorage.setItem('eduquest_music', this.musicEnabled ? 'true' : 'false');
    if (this.musicEnabled) {
      this.startAmbientMusic();
    } else {
      this.stopAmbientMusic();
    }
    window.dispatchEvent(new Event('soundsettingschange'));
    return this.musicEnabled;
  }

  startAmbientMusic() {
    if (!this.musicEnabled) return;
    try {
      this.initContext();
      if (!this.ctx) return;
      this.stopAmbientMusic();

      this.bgmOscillator = this.ctx.createOscillator();
      this.bgmGain = this.ctx.createGain();

      this.bgmOscillator.type = 'sine';
      this.bgmOscillator.frequency.setValueAtTime(220, this.ctx.currentTime); // gentle A3

      this.bgmGain.gain.setValueAtTime(0.02, this.ctx.currentTime); // very subtle background

      this.bgmOscillator.connect(this.bgmGain);
      this.bgmGain.connect(this.ctx.destination);
      this.bgmOscillator.start();
    } catch (e) {}
  }

  stopAmbientMusic() {
    try {
      if (this.bgmOscillator) {
        this.bgmOscillator.stop();
        this.bgmOscillator.disconnect();
        this.bgmOscillator = null;
      }
    } catch (e) {}
  }
}

export const audioEngine = new SoundEngine();
