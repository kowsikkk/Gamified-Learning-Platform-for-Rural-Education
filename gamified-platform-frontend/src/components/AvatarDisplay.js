import React from 'react';

export const AVATAR_MAP = {
  boy: { icon: '👦', label: 'Scholar Boy', bg: '#3b82f6' },
  girl: { icon: '👧', label: 'Scholar Girl', bg: '#ec4899' },
  robot: { icon: '🤖', label: 'Cyber Bot', bg: '#06b6d4' },
  farmer: { icon: '👨‍🌾', label: 'Green Farmer', bg: '#10b981' },
  doctor: { icon: '👩‍⚕️', label: 'Health Hero', bg: '#ef4444' },
  scientist: { icon: '🧑‍🔬', label: 'Scientist', bg: '#8b5cf6' },
  wizard: { icon: '🧙‍♂️', label: 'Math Wizard', bg: '#f59e0b' },
  lion: { icon: '🦁', label: 'Brave Lion', bg: '#d97706' },
  owl: { icon: '🦉', label: 'Wise Owl', bg: '#6366f1' },
  peacock: { icon: '🦚', label: 'Royal Peacock', bg: '#0284c7' }
};

export const FRAME_MAP = {
  none: { border: 'none', shadow: 'none' },
  bronze: { border: '2px solid #cd7f32', shadow: '0 0 6px rgba(205, 127, 50, 0.5)' },
  silver: { border: '2.5px solid #c0c0c0', shadow: '0 0 8px rgba(192, 192, 192, 0.6)' },
  gold: { border: '3px solid #ffd700', shadow: '0 0 12px rgba(255, 215, 0, 0.8)' },
  diamond: { border: '3px solid #67e8f9', shadow: '0 0 14px rgba(103, 232, 249, 0.9)' },
  floral: { border: '3px dashed #f472b6', shadow: '0 0 10px rgba(244, 114, 182, 0.6)' }
};

const AvatarDisplay = ({ avatar = 'boy', frame = 'none', size = 44, style = {} }) => {
  const av = AVATAR_MAP[avatar] || AVATAR_MAP.boy;
  const fr = FRAME_MAP[frame] || FRAME_MAP.none;

  return (
    <div
      style={{
        width: size,
        height: size,
        borderRadius: '50%',
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        fontSize: size * 0.55,
        backgroundColor: `${av.bg}25`,
        border: fr.border,
        boxShadow: fr.shadow,
        userSelect: 'none',
        flexShrink: 0,
        position: 'relative',
        ...style
      }}
      title={`${av.label} (${frame !== 'none' ? frame + ' frame' : 'no frame'})`}
    >
      <span>{av.icon}</span>
    </div>
  );
};

export default AvatarDisplay;
