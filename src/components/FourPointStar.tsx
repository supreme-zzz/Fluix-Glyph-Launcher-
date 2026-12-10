import React from 'react';

interface FourPointStarProps {
  className?: string;
  color?: string;
  style?: React.CSSProperties;
}

export const FourPointStar: React.FC<FourPointStarProps> = ({
  className = 'w-5 h-5',
  color = 'currentColor',
  style,
}) => (
  <svg viewBox="0 0 24 24" fill={color} className={className} style={style} aria-hidden="true">
    <path d="M12 1L14.6 9.4L23 12L14.6 14.6L12 23L9.4 14.6L1 12L9.4 9.4Z" />
  </svg>
);

export const FluixAppIcon: React.FC<{ size?: 'sm' | 'md' | 'lg' }> = ({ size = 'md' }) => {
  const box = size === 'sm' ? 'w-7 h-7 rounded-lg' : size === 'lg' ? 'w-16 h-16 rounded-2xl' : 'w-9 h-9 rounded-xl';
  const star = size === 'sm' ? 'w-4 h-4' : size === 'lg' ? 'w-9 h-9' : 'w-5 h-5';
  return (
    <div className={`${box} bg-white border border-neutral-200 flex items-center justify-center shrink-0`}>
      <FourPointStar className={star} color="#000000" />
    </div>
  );
};
