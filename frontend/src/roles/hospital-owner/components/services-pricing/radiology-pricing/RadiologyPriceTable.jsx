export default function RadiologyPriceTable({ records, renderRow }) {
  return <tbody>{records.map(renderRow)}</tbody>;
}
