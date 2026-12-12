import type { LineSeries } from '../../dataHooks/model/graph/LineSeries';
import type { ParsedPerformanceGraph } from '../../dataHooks/model/graph/performance/PerformanceGraph';

self.onmessage = (e: MessageEvent<LineSeries>) => {
    const performanceData = e.data;
    const playersOnline: LineSeries = [];
    const tps: LineSeries = [];
    const cpu: LineSeries = [];
    const ram: LineSeries = [];
    const entities: LineSeries = [];
    const chunks: LineSeries = [];
    const disk: LineSeries = [];
    const msptAverage: LineSeries = [];
    const mspt95thPercentile: LineSeries = [];
    const msptJitterAverage: LineSeries = [];
    const msptJitterMax: LineSeries = [];

    let i = 0;
    const length = performanceData.length;

    for (i; i < length; i++) {
        const entry = performanceData[i];
        const date = entry[0];
        playersOnline[i] = [date, entry[1]];
        tps[i] = [date, entry[2]];
        cpu[i] = [date, entry[3]];
        ram[i] = [date, entry[4]];
        entities[i] = [date, entry[5]];
        chunks[i] = [date, entry[6]];
        disk[i] = [date, entry[7]];
        msptAverage[i] = [date, entry[8]];
        mspt95thPercentile[i] = [date, entry[9]];
        msptJitterAverage[i] = [date, entry[10]];
        msptJitterMax[i] = [date, entry[11]];
    }
    const processedData: ParsedPerformanceGraph = {
        playersOnline,
        tps,
        cpu,
        ram,
        entities,
        chunks,
        disk,
        msptAverage,
        mspt95thPercentile,
        msptJitterAverage,
        msptJitterMax,
    };
    self.postMessage(processedData);
};
