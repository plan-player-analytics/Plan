import { doGetRequest, staticSite } from './backendConfiguration';

export const fetchNetworkPingTable = async (timestamp: number) => {
    let url = `/v1/network/pingTable`;
    if (staticSite) url = `/data/network-pingTable.json`;
    return doGetRequest(url, timestamp);
};

export const fetchNetworkStatistics = async (
    timestamp: number,
    aggregate: boolean,
) => {
    let url = `/v1/statistics${aggregate ? '?aggregate=true' : ''}`;
    if (staticSite)
        url = `/data/statistics-${aggregate ? '-aggregate' : ''}.json`;
    return doGetRequest(url, timestamp);
};
