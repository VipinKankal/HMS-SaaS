export default function DoctorFeeTable({ records, renderRow }) {
  return <tbody>{records.map(renderRow)}</tbody>;
}
