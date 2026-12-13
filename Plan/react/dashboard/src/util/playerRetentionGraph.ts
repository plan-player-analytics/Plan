import type { AddressGroup } from '../hooks/model/Preferences';

export type PlayerRetentionPoint = {
    registerDate: number;
    lastSeenDate: number;
    timeDifference: number;
    playtime: number;
    playerUUID: string;
};

export type PlayerRetentionGraphSeries = {
    name: string;
    data: Array<[number, number]>;
};

export type PlayerRetentionGraphInput = {
    retentionData: PlayerRetentionPoint[];
    playerAddresses: Record<string, string>;
    addressGroups: AddressGroup[];
    groupBy: string;
    start: number;
    time: number;
    increment: number;
    axis: string;
    yAxis: string;
};

export const createPlayerRetentionGraphWorker = (
    input: PlayerRetentionGraphInput,
) => {
    const worker = new Worker(
        new URL('./workers/playerRetentionGraphWorker.ts', import.meta.url),
        { type: 'module' },
    );
    const promise = new Promise<PlayerRetentionGraphSeries[]>(
        (resolve, reject) => {
            worker.onmessage = (
                event: MessageEvent<PlayerRetentionGraphSeries[]>,
            ) => {
                worker.terminate();
                resolve(event.data);
            };
            worker.onerror = (event: ErrorEvent) => {
                worker.terminate();
                reject(new Error(event.message));
            };
            worker.onmessageerror = () => {
                worker.terminate();
                reject(
                    new Error('Player retention worker returned invalid data'),
                );
            };
            try {
                worker.postMessage(input);
            } catch (error) {
                worker.terminate();
                reject(error);
            }
        },
    );
    return {
        promise,
        terminate: () => worker.terminate(),
    };
};
