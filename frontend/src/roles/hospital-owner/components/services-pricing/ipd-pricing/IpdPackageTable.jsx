export default function IpdPackageTable({ records, renderRow }) {
  return <tbody>{records.map(renderRow)}</tbody>;
}
