


export default function Btn({ children, variant = 'primary', className = '', ...props }) { return <button type="button" className={`btn btn-${variant} ${className}`} {...props}>{children}</button>; }
