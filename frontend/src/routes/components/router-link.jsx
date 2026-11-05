import { Link } from 'react-router-dom';

function RouterLink({ href, ref, ...other }) {
  return <Link ref={ref} to={href} {...other} />;
}
export { RouterLink };
