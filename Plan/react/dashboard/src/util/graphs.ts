import { localeService } from '../service/localeService.js';
import type Highcharts from 'highcharts/esm/highstock';
import type { TFunction } from 'i18next';
import type { LineSeries } from '../dataHooks/model/graph/LineSeries';
import type { ParsedPerformanceGraph } from '../dataHooks/model/graph/performance/PerformanceGraph';

export const translateLinegraphButtons = (t: TFunction) => {
    const formatter = new Intl.DurationFormat(
        localeService.getIntlFriendlyLocale(),
        {
            style: 'narrow',
        },
    );
    const format = ({
        hours = 0,
        days = 0,
    }: {
        hours?: number;
        days?: number;
    }) =>
        formatter.format({
            days: days > 0 ? Math.floor(days) : undefined,
            hours: hours > 0 ? Math.floor(hours) : undefined,
        });

    return [
        {
            type: 'hour',
            count: 12,
            text: format({ hours: 12 }),
        },
        {
            type: 'hour',
            count: 24,
            text: format({ hours: 24 }),
        },
        {
            type: 'day',
            count: 7,
            text: format({ days: 7 }),
        },
        {
            type: 'month',
            count: 1,
            text: format({ days: 30 }),
        },
        {
            type: 'all',
            text: t('html.label.all'),
        },
    ];
};
export const tooltip = {
    twoDecimals: { valueDecimals: 2 },
    zeroDecimals: { valueDecimals: 0 },
};

export const mapPerformanceDataToSeries = (
    performanceData: LineSeries,
): Promise<ParsedPerformanceGraph> => {
    const worker = new Worker(
        new URL('./workers/performanceGraphWorker.ts', import.meta.url),
        { type: 'module' },
    );
    return new Promise<ParsedPerformanceGraph>((resolve, reject) => {
        worker.onmessage = (e: MessageEvent<ParsedPerformanceGraph>) => {
            resolve(e.data);
            worker.terminate();
        };
        worker.onerror = (e: ErrorEvent) => {
            reject(new Error(e.message));
            worker.terminate();
        };
        worker.postMessage(performanceData);
    });
};

export const yAxisConfigurations: Record<string, Highcharts.YAxisOptions> = {
    PLAYERS_ONLINE: {
        labels: {
            formatter: function () {
                return this.value + ' P';
            },
        },
        softMin: 0,
        softMax: 2,
    },
    TPS: {
        opposite: true,
        labels: {
            formatter: function () {
                return this.value + ' TPS';
            },
        },
        softMin: 0,
        softMax: 20,
    },
    MSPT: {
        opposite: true,
        labels: {
            formatter: function () {
                return localeService.localizePing(this.value);
            },
        },
        softMin: 0,
        softMax: 50,
    },
    CPU: {
        opposite: true,
        labels: {
            formatter: function () {
                return this.value + '%';
            },
        },
        softMin: 0,
        softMax: 100,
    },
    RAM_OR_DISK: {
        labels: {
            formatter: function () {
                return this.value + ' MB';
            },
        },
        softMin: 0,
    },
    ENTITIES: {
        opposite: true,
        labels: {
            formatter: function () {
                return this.value + ' E';
            },
        },
        softMin: 0,
        softMax: 2,
    },
    CHUNKS: {
        labels: {
            formatter: function () {
                return this.value + ' C';
            },
        },
        softMin: 0,
    },
};
