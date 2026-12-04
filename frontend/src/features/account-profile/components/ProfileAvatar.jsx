function getInitials(name = '') {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase() || 'HA';
}

export function ProfileAvatar({ name, photoUrl, onUpload, onRemove, editing = false, showActions = true }) {
  const inputId = 'account-profile-photo-input';

  return (
    <div className="profile-photo-row">
      <div className="profile-photo" role="img" aria-label={`${name} profile photo`}>
        {photoUrl ? <img src={photoUrl} alt="" aria-hidden="true" /> : <span aria-hidden="true">{getInitials(name)}</span>}
      </div>
      <div className="profile-photo-copy">
        <strong>{name}</strong>
        <span>{showActions ? 'Upload a photo for your account.' : 'Profile photo uploads are not available.'}</span>
        {showActions && (
          <div className="profile-photo-actions">
            <input
              id={inputId}
              className="sr-only"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={(event) => {
                const file = event.target.files?.[0];
                if (file) onUpload?.(file);
                event.target.value = '';
              }}
              aria-label="Upload profile photo"
            />
            <button type="button" className="secondary-button" disabled={!editing} onClick={() => document.getElementById(inputId)?.click()}>
              Change Photo
            </button>
            <button type="button" className="profile-remove-photo" disabled={!editing || !photoUrl} onClick={onRemove}>
              Remove
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
