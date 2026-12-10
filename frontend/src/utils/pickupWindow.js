export function getPickupWindow(start, end) {
  if (typeof start !== 'string' || typeof end !== 'string' || start.length < 16 || end.length < 16) return null;

  const formatDate = (value) => {
    const [year, month, day] = value.slice(0, 10).split('-');
    return `${day}/${month}/${year}`;
  };
  const startDate = formatDate(start);
  const endDate = formatDate(end);
  const startTime = start.slice(11, 16);
  const endTime = end.slice(11, 16);

  return {
    sameDay: start.slice(0, 10) === end.slice(0, 10),
    startDate,
    endDate,
    startTime,
    endTime,
    start: `${startDate} ${startTime}`,
    end: `${endDate} ${endTime}`,
  };
}
