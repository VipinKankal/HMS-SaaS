export default function LaboratoryPriceTable({ records, renderRow }) {
  return <tbody>{records.map(renderRow)}</tbody>;
}
