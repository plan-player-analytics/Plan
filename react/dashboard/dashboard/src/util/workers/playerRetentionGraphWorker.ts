import type {
    PlayerRetentionGraphInput,
    PlayerRetentionGraphSeries,
    PlayerRetentionPoint,
} from '../playerRetentionGraph';

const getWeek = (date: Date) => {
    const onejan = new Date(date.getFullYear(), 0, 1);
    const today = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const dayOfYear =
        (today.getTime() - onejan.getTime() + 86400000) / 86400000;
    return Math.ceil(dayOfYear / 7);
};

const mapToData = (
    dataToMap: PlayerRetentionPoint[],
    input: PlayerRetentionGraphInput,
): Array<[number, number]> => {
    const total = dataToMap.length;
    let seriesData: Array<[number, number]>;
    switch (input.axis) {
        case 'deltas': {
            const retainedBasedOnDeltas: Array<[number, number]> = [];
            const firstRegisterDeltasStart =
                dataToMap[0].registerDate -
                (dataToMap[0].registerDate % input.increment);
            let previousRetained = -1;
            for (
                let date = firstRegisterDeltasStart;
                date < input.time;
                date += input.increment
            ) {
                const retainedSince = dataToMap.filter(
                    (player) =>
                        player.registerDate <= date &&
                        player.lastSeenDate >= date,
                ).length;
                retainedBasedOnDeltas.push([
                    date,
                    input.yAxis === 'percentage'
                        ? (retainedSince * 100) / total
                        : retainedSince,
                ]);
                if (previousRetained === retainedSince && retainedSince <= 0.5)
                    break;
                if (previousRetained !== -1 || retainedSince > 0)
                    previousRetained = retainedSince;
            }
            seriesData = retainedBasedOnDeltas;
            break;
        }
        case 'date': {
            const retainedBasedOnDate: Array<[number, number]> = [];
            const firstRegisterDateStart =
                dataToMap[0].registerDate -
                (dataToMap[0].registerDate % input.increment);
            for (
                let date = firstRegisterDateStart;
                date < input.time;
                date += input.increment
            ) {
                const retainedSince = dataToMap.filter(
                    (player) => player.lastSeenDate >= date,
                ).length;
                retainedBasedOnDate.push([
                    date,
                    input.yAxis === 'percentage'
                        ? (retainedSince * 100) / total
                        : retainedSince,
                ]);
                if (retainedSince < 0.5) break;
            }
            seriesData = retainedBasedOnDate;
            break;
        }
        case 'time': {
            const retainedBasedOnTime: Array<[number, number]> = [];
            for (let i = 0; i < input.time; i += input.increment) {
                const retainedSince = dataToMap.filter(
                    (point) => point.timeDifference > i,
                ).length;
                retainedBasedOnTime.push([
                    i / input.increment,
                    input.yAxis === 'percentage'
                        ? (retainedSince * 100.0) / total
                        : retainedSince,
                ]);
                if (retainedSince < 0.5) break;
            }
            seriesData = retainedBasedOnTime;
            break;
        }
        case 'playtime':
        default: {
            const retainedBasedOnPlaytime: Array<[number, number]> = [];
            for (let i = input.start; i < input.time; i += input.increment) {
                const retainedSince = dataToMap.filter(
                    (point) => point.playtime > i - input.start,
                ).length;
                retainedBasedOnPlaytime.push([
                    (i - input.start) / input.increment,
                    input.yAxis === 'percentage'
                        ? (retainedSince * 100) / total
                        : retainedSince,
                ]);
                if (retainedSince < 0.5) break;
            }
            seriesData = retainedBasedOnPlaytime;
            break;
        }
    }
    return seriesData;
};

const groupRetentionData = (
    filtered: PlayerRetentionPoint[],
    input: PlayerRetentionGraphInput,
) => {
    const grouped: Record<string, PlayerRetentionPoint[]> = {};
    for (const point of filtered) {
        const date = new Date(point.registerDate);
        switch (input.groupBy) {
            case 'days': {
                const day = date.toISOString().substring(0, 10);
                if (!grouped[day]) grouped[day] = [];
                grouped[day].push(point);
                break;
            }
            case 'weeks': {
                const week = date.getUTCFullYear() + '-week-' + getWeek(date);
                if (!grouped[week]) grouped[week] = [];
                grouped[week].push(point);
                break;
            }
            case 'months': {
                const month = date.toISOString().substring(0, 7);
                if (!grouped[month]) grouped[month] = [];
                grouped[month].push(point);
                break;
            }
            case 'years': {
                const year = date.getUTCFullYear();
                if (!grouped[year]) grouped[year] = [];
                grouped[year].push(point);
                break;
            }
            case 'joinAddress': {
                const joinAddress = input.playerAddresses[point.playerUUID];
                const matchingGroups = input.addressGroups.filter((group) =>
                    group.addresses.includes(joinAddress),
                );
                for (const group of matchingGroups) {
                    if (!grouped[group.name]) grouped[group.name] = [];
                    grouped[group.name].push(point);
                }
                break;
            }
            case 'none':
            default:
                grouped.all = filtered;
                break;
        }
    }
    return grouped;
};

self.onmessage = (event: MessageEvent<PlayerRetentionGraphInput>) => {
    const input = event.data;
    const filtered = input.retentionData
        .filter((point) => point.registerDate > input.start)
        .sort((left, right) => left.registerDate - right.registerDate);
    const grouped = groupRetentionData(filtered, input);
    const series: PlayerRetentionGraphSeries[] = [];
    for (const [name, groupData] of Object.entries(grouped)) {
        const data = mapToData(groupData, input);
        if (data.filter((point) => point[1] === 0).length === data.length) {
            continue;
        }
        series.push({ name, data });
    }
    self.postMessage(series);
};
