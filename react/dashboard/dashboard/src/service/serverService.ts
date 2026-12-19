import { doGetRequest, staticSite } from './backendConfiguration';

export const fetchServerIdentity = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/serverIdentity?server=${identifier}`;
    if (staticSite) url = `/data/serverIdentity-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchOnlineActivityOverview = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/onlineInsights?server=${identifier}&justInsights=true`;
    if (staticSite) url = `/data/onlineInsights-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchExtensionData = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/extensionData?server=${identifier}`;
    if (staticSite) url = `/data/extensionData-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchKills = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/kills?server=${identifier}`;
    if (staticSite) url = `/data/kills-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPlayersTable = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchPlayersTableServer(timestamp, identifier);
    } else {
        return await fetchPlayersTableNetwork(timestamp);
    }
};

const fetchPlayersTableServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/playersTable?server=${identifier}`;
    if (staticSite) url = `/data/playersTable-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchPlayersTableNetwork = async (timestamp: number | undefined) => {
    let url = `/v1/playersTable`;
    if (staticSite) url = `/data/playersTable.json`;
    return doGetRequest(url, timestamp);
};

export const fetchAllowlistBounces = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/gameAllowlistBounces?server=${identifier}`;
    if (staticSite) url = `/data/gameAllowlistBounces-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPingTable = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/pingTable?server=${identifier}`;
    if (staticSite) url = `/data/pingTable-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPlayersOnlineGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchPlayersOnlineGraphServer(timestamp, identifier);
    } else {
        return await fetchPlayersOnlineGraphNetwork(timestamp);
    }
};

const fetchPlayersOnlineGraphServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=playersOnline&server=${identifier}`;
    if (staticSite) url = `/data/graph-playersOnline_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchPlayersOnlineGraphNetwork = async (
    timestamp: number | undefined,
) => {
    let url = `/v1/graph?type=playersOnlineProxies`;
    if (staticSite) url = `/data/graph-playersOnlineProxies.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPlayerbaseDevelopmentGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchPlayerbaseDevelopmentGraphServer(
            timestamp,
            identifier,
        );
    } else {
        return await fetchPlayerbaseDevelopmentGraphNetwork(timestamp);
    }
};

const fetchPlayerbaseDevelopmentGraphServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=activity&server=${identifier}`;
    if (staticSite) url = `/data/graph-activity_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchPlayerbaseDevelopmentGraphNetwork = async (
    timestamp: number | undefined,
) => {
    let url = `/v1/graph?type=activity`;
    if (staticSite) url = `/data/graph-activity.json`;
    return doGetRequest(url, timestamp);
};

export const fetchDayByDayGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchDayByDayGraphServer(timestamp, identifier);
    } else {
        return await fetchDayByDayGraphNetwork(timestamp);
    }
};

const fetchDayByDayGraphServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=uniqueAndNew&server=${identifier}`;
    if (staticSite) url = `/data/graph-uniqueAndNew_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchDayByDayGraphNetwork = async (timestamp: number | undefined) => {
    let url = `/v1/graph?type=uniqueAndNew`;
    if (staticSite) url = `/data/graph-uniqueAndNew.json`;
    return doGetRequest(url, timestamp);
};

export const fetchHourByHourGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchHourByHourGraphServer(timestamp, identifier);
    } else {
        return await fetchHourByHourGraphNetwork(timestamp);
    }
};

const fetchHourByHourGraphServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=hourlyUniqueAndNew&server=${identifier}`;
    if (staticSite) url = `/data/graph-hourlyUniqueAndNew_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchHourByHourGraphNetwork = async (timestamp: number | undefined) => {
    let url = `/v1/graph?type=hourlyUniqueAndNew`;
    if (staticSite) url = `/data/graph-hourlyUniqueAndNew.json`;
    return doGetRequest(url, timestamp);
};

export const fetchServerCalendarGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=serverCalendar&server=${identifier}`;
    if (staticSite) url = `/data/graph-serverCalendar_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchNetworkCalendarGraph = async (
    timestamp: number | undefined,
) => {
    let url = `/v1/graph?type=serverCalendar`;
    if (staticSite) url = `/data/graph-serverCalendar.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPunchCardGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=punchCard&server=${identifier}`;
    if (staticSite) url = `/data/graph-punchCard_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchGeolocations = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchGeolocationsServer(timestamp, identifier);
    } else {
        return await fetchGeolocationsNetwork(timestamp);
    }
};

const fetchGeolocationsServer = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=geolocation&server=${identifier}`;
    if (staticSite) url = `/data/graph-geolocation_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchGeolocationsNetwork = async (timestamp: number | undefined) => {
    let url = `/v1/graph?type=geolocation`;
    if (staticSite) url = `/data/graph-geolocation.json`;
    return doGetRequest(url, timestamp);
};

export const fetchOptimizedPerformance = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=optimizedPerformance&server=${identifier}`;
    if (staticSite) url = `/data/graph-optimizedPerformance_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPingGraph = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=aggregatedPing&server=${identifier}`;
    if (staticSite) url = `/data/graph-aggregatedPing_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchJoinAddressByDay = async (
    timestamp: number | undefined,
    addresses: string[],
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchJoinAddressByDayServer(
            timestamp,
            addresses,
            identifier,
        );
    } else {
        return await fetchJoinAddressByDayNetwork(timestamp, addresses);
    }
};

const fetchJoinAddressByDayServer = async (
    timestamp: number | undefined,
    addresses: string[],
    identifier: string | undefined,
) => {
    let url = `/v1/graph?type=joinAddressByDay&server=${identifier}&addresses=${addresses.join(',')}`;
    if (staticSite) url = `/data/graph-joinAddressByDay_${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchJoinAddressByDayNetwork = async (
    timestamp: number | undefined,
    addresses: string[],
) => {
    let url = `/v1/graph?type=joinAddressByDay&addresses=${addresses.join(',')}`;
    if (staticSite) url = `/data/graph-joinAddressByDay.json`;
    return doGetRequest(url, timestamp);
};

export const fetchRetentionData = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    if (identifier) {
        return await fetchServerRetentionData(timestamp, identifier);
    } else {
        return await fetchNetworkRetentionData(timestamp);
    }
};

const fetchServerRetentionData = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/retention?server=${identifier}`;
    if (staticSite) url = `/data/retention-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchNetworkRetentionData = async (timestamp: number | undefined) => {
    let url = `/v1/retention`;
    if (staticSite) url = `/data/retention.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPlayerJoinAddresses = async (
    timestamp: number | undefined,
    identifier: string | undefined,
    justList: boolean,
) => {
    if (identifier) {
        return await fetchServerPlayerJoinAddresses(
            timestamp,
            identifier,
            justList,
        );
    } else {
        return await fetchNetworkPlayerJoinAddresses(timestamp, justList);
    }
};

const fetchServerPlayerJoinAddresses = async (
    timestamp: number | undefined,
    identifier: string | undefined,
    justList: boolean,
) => {
    let url = `/v1/joinAddresses?server=${identifier}${justList ? '&listOnly=true' : ''}`;
    if (staticSite) url = `/data/joinAddresses-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

const fetchNetworkPlayerJoinAddresses = async (
    timestamp: number | undefined,
    justList: boolean,
) => {
    let url = `/v1/joinAddresses${justList ? '?listOnly=true' : ''}`;
    if (staticSite) url = `/data/joinAddresses.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPluginHistory = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/pluginHistory?server=${identifier}`;
    if (staticSite) url = `/data/pluginHistory-${identifier}.json`;
    return doGetRequest(url, timestamp);
};

export const fetchPlayersOnline = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = identifier
        ? `/v1/playersOnline?date=${timestamp}&server=${identifier}`
        : `/v1/playersOnline?date=${timestamp}`;
    return doGetRequest(url, timestamp);
};

export const fetchStatistics = async (
    timestamp: number | undefined,
    identifier: string | undefined,
) => {
    let url = `/v1/statistics?server=${identifier}`;
    if (staticSite) url = `/data/statistics-${identifier}.json`;
    return doGetRequest(url, timestamp);
};
