import React, { useEffect, useState } from 'react';
import { Eye } from 'lucide-react';
import { getValidPhotoUrls, markPhotoFailed } from '../utils/photoHelper';

interface DonationPhotoStripProps {
  photoUrls?: string[] | null;
  size?: 'sm' | 'lg';
  borderClassName?: string;
  emptyFallback?: React.ReactNode;
  onSelectPhoto?: (url: string) => void;
}

/**
 * Renders donation photos while gracefully suppressing legacy/missing (404) images.
 * When all photos fail to load, renders emptyFallback (or null on cards to avoid blank gaps).
 */
export const DonationPhotoStrip: React.FC<DonationPhotoStripProps> = ({
  photoUrls,
  size = 'sm',
  borderClassName = 'border-[#E5E7EB]',
  emptyFallback = null,
  onSelectPhoto,
}) => {
  const [validUrls, setValidUrls] = useState<string[]>(() => getValidPhotoUrls(photoUrls));

  useEffect(() => {
    setValidUrls(getValidPhotoUrls(photoUrls));
  }, [photoUrls]);

  const handleImageError = (failedUrl: string) => {
    markPhotoFailed(failedUrl);
    setValidUrls((prev) => prev.filter((url) => url !== failedUrl));
  };

  if (validUrls.length === 0) {
    return <>{emptyFallback}</>;
  }

  if (size === 'lg') {
    return (
      <div className="flex gap-3 overflow-x-auto pb-2">
        {validUrls.map((fullUrl, idx) => (
          <button
            key={fullUrl}
            type="button"
            onClick={() => onSelectPhoto?.(fullUrl)}
            className={`group relative rounded-xl overflow-hidden border ${borderClassName} hover:border-[#7567E8] transition-colors shrink-0`}
          >
            <img
              src={fullUrl}
              alt={`Donation attachment ${idx + 1}`}
              className="w-24 h-24 object-cover group-hover:scale-105 transition-transform duration-200"
              onError={() => handleImageError(fullUrl)}
            />
            <div className="absolute inset-0 bg-[#111827]/30 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
              <Eye className="w-5 h-5 text-white" />
            </div>
          </button>
        ))}
      </div>
    );
  }

  return (
    <div className="flex gap-2 overflow-x-auto pb-2 mb-3">
      {validUrls.map((fullUrl, idx) => (
        <img
          key={fullUrl}
          src={fullUrl}
          alt={`Donation attachment ${idx + 1}`}
          className={`w-14 h-14 object-cover rounded-lg border ${borderClassName} shrink-0`}
          onError={() => handleImageError(fullUrl)}
        />
      ))}
    </div>
  );
};
