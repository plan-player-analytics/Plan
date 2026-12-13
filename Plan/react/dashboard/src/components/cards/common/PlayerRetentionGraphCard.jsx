import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Card, Col, Row } from 'react-bootstrap';
import CardHeader from '../CardHeader.tsx';
import { faUsersViewfinder } from '@fortawesome/free-solid-svg-icons';
import { useTranslation } from 'react-i18next';
import ExtendableCardBody from '../../layout/extension/ExtendableCardBody.tsx';
import { BasicDropdown } from '../../input/BasicDropdown.tsx';
import { useDataRequest } from '../../../hooks/dataFetchHook';
import {
    fetchPlayerJoinAddresses,
    fetchRetentionData,
} from '../../../service/serverService';
import { ErrorViewCard } from '../../../views/ErrorView.tsx';
import { CardLoader, ChartLoader } from '../../navigation/Loader.tsx';
import { tooltip } from '../../../util/graphs';
import { hsvToRgb, randomHSVColor, rgbToHexString } from '../../../util/colors';
import { createPlayerRetentionGraphWorker } from '../../../util/playerRetentionGraph';
import LineGraph from '../../graphs/LineGraph';
import FunctionPlotGraph from '../../graphs/FunctionPlotGraph';
import { useTheme } from '../../../hooks/themeHook.tsx';
import { useNavigation } from '../../../hooks/navigationHook.tsx';
import { FontAwesomeIcon as Fa } from '@fortawesome/react-fontawesome';
import { faQuestionCircle } from '@fortawesome/free-regular-svg-icons';
import { useJoinAddressListContext } from '../../../hooks/context/joinAddressListContextHook.tsx';

const dayMs = 24 * 3600000;

const PlayerRetentionGraphCard = ({
    identifier,
    selectedGroupBy,
    setSelectedGroupBy,
}) => {
    const { t } = useTranslation();
    const { nightModeEnabled } = useTheme();
    const { setHelpModalTopic } = useNavigation();
    const openHelp = useCallback(
        () => setHelpModalTopic('player-retention-graph'),
        [setHelpModalTopic],
    );

    const time = useMemo(() => Date.now(), []);

    const { data, loadingError } = useDataRequest(fetchRetentionData, [
        identifier,
    ]);
    const { data: joinAddressData, loadingError: joinAddressLoadingError } =
        useDataRequest(fetchPlayerJoinAddresses, [identifier]);

    const { list, playerAddresses } = useJoinAddressListContext();

    const [selectedWindow, setSelectedWindow] = useState('days');
    const windowOptions = useMemo(
        () => [
            {
                name: 'hours',
                displayName: t('html.label.time.hours'),
                increment: 3600000,
            },
            {
                name: 'days',
                displayName: t('html.label.time.days'),
                increment: dayMs,
            },
            {
                name: 'weeks',
                displayName: t('html.label.time.weeks'),
                increment: 7 * dayMs,
            },
            {
                name: 'months',
                displayName: t('html.label.time.months'),
                increment: 30 * dayMs,
            },
        ],
        [t],
    );
    const [selectedGroup, setSelectedGroup] = useState('registered-7d');
    const groupOptions = useMemo(
        () => [
            {
                name: 'registered-7d',
                displayName: t('html.label.retention.inLast7d'),
                start: time - 7 * dayMs,
            },
            {
                name: 'registered-30d',
                displayName: t('html.label.retention.inLast30d'),
                start: time - 30 * dayMs,
            },
            {
                name: 'registered-3m',
                displayName: t('html.label.retention.inLast90d'),
                start: time - 3 * 30 * dayMs,
            },
            {
                name: 'registered-6m',
                displayName: t('html.label.retention.inLast180d'),
                start: time - 6 * 30 * dayMs,
            },
            {
                name: 'registered-1y',
                displayName: t('html.label.retention.inLast365d'),
                start: time - 365 * dayMs,
            },
            {
                name: 'registered-2y',
                displayName: t('html.label.retention.inLast730d'),
                start: time - 2 * 365 * dayMs,
            },
            {
                name: 'registered-ever',
                displayName: t('html.label.retention.inAnytime'),
                start: 0,
            },
        ],
        [t, time],
    );
    // State moved to higher level for join address group selection
    const groupByOptions = useMemo(
        () => [
            {
                name: 'none',
                displayName: t('html.label.retention.groupByNone'),
            },
            { name: 'days', displayName: t('html.label.time.day') },
            { name: 'weeks', displayName: t('html.label.time.week') },
            { name: 'months', displayName: t('html.label.time.month') },
            { name: 'years', displayName: t('html.label.time.year') },
            { name: 'joinAddress', displayName: t('html.label.joinAddress') },
        ],
        [t],
    );
    const [selectedYAxis, setSelectedYAxis] = useState('percentage');
    const yAxisOptions = useMemo(
        () => [
            {
                name: 'percentage',
                displayName: t('html.label.unit.percentage'),
            },
            { name: 'count', displayName: t('html.label.unit.playerCount') },
            {
                name: 'count-stacked',
                displayName:
                    t('html.label.unit.playerCount') +
                    ' (' +
                    t('html.label.stacked') +
                    ')',
            },
        ],
        [t],
    );
    const [selectedAxis, setSelectedAxis] = useState('time');
    const axisOptions = useMemo(
        () => [
            {
                name: 'time',
                displayName: t('html.label.retention.timeSinceRegistered'),
            },
            { name: 'playtime', displayName: t('html.label.playtime') },
            { name: 'date', displayName: t('html.label.time.date') },
            {
                name: 'deltas',
                displayName:
                    t('html.label.time.date') +
                    ' > ' +
                    t('html.label.registered'),
            },
        ],
        [t],
    );

    const [series, setSeries] = useState([]);
    const [graphOptions, setGraphOptions] = useState({ title: { text: '' } });
    const [seriesLoading, setSeriesLoading] = useState(true);

    useEffect(() => {
        const retentionData = data?.playerRetention ?? [];
        if (!data || (!playerAddresses && retentionData.length > 0)) return;
        let workerActive = true;
        setSeriesLoading(true);

        const start = groupOptions.find(
            (option) => option.name === selectedGroup,
        ).start;
        const timeIncrement = windowOptions.find(
            (option) => option.name === selectedWindow,
        ).increment;
        const input = {
            retentionData,
            playerAddresses: playerAddresses ?? {},
            addressGroups: list,
            groupBy: selectedGroupBy,
            start,
            time,
            increment: timeIncrement,
            axis: selectedAxis,
            yAxis: selectedYAxis,
        };

        const worker = createPlayerRetentionGraphWorker(input);
        worker.promise
            .then((mappedSeries) => {
                if (!workerActive) return;
                let colorIndex = 1;
                setSeries(
                    mappedSeries.map(({ name, data }) => ({
                        name,
                        type:
                            selectedYAxis === 'count-stacked'
                                ? 'areaspline'
                                : 'spline',
                        tooltip: tooltip.twoDecimals,
                        data,
                        color: rgbToHexString(
                            hsvToRgb(randomHSVColor(colorIndex++)),
                        ),
                    })),
                );
                setSeriesLoading(false);
            })
            .catch((error) => {
                if (workerActive) {
                    console.error(error);
                    setSeriesLoading(false);
                }
            });
        return () => {
            workerActive = false;
            worker.terminate();
        };
    }, [
        data,
        playerAddresses,
        list,
        selectedGroupBy,
        groupOptions,
        selectedGroup,
        time,
        windowOptions,
        selectedWindow,
        selectedAxis,
        selectedYAxis,
        setSeries,
    ]);

    useEffect(() => {
        const windowName = windowOptions.find(
            (option) => option.name === selectedWindow,
        ).displayName;
        const unitLabel =
            selectedYAxis === 'percentage'
                ? t('html.label.retention.retainedPlayersPercentage')
                : t('html.label.players');
        const axisName = axisOptions.find(
            (option) => option.name === selectedAxis,
        ).displayName;
        setGraphOptions({
            title: { text: '' },
            rangeSelector:
                selectedAxis === 'date'
                    ? {
                          selected: 2,
                          buttons: [
                              {
                                  type: 'day',
                                  count: 7,
                                  text: '7d',
                              },
                              {
                                  type: 'month',
                                  count: 1,
                                  text: '30d',
                              },
                              {
                                  type: 'all',
                                  text: 'All',
                              },
                          ],
                      }
                    : undefined,
            chart: {
                zooming: {
                    type: 'xy',
                },
            },
            plotOptions: {
                areaspline: {
                    fillOpacity: nightModeEnabled ? 0.2 : 0.4,
                    stacking: 'normal',
                },
            },
            legend: {
                enabled: selectedGroupBy !== 'none',
            },
            xAxis: {
                zoomEnabled: true,
                title: {
                    text:
                        selectedAxis === 'date' || selectedAxis === 'deltas'
                            ? t('html.label.time.date')
                            : axisName + ' (' + windowName + ')',
                },
            },
            yAxis: {
                zoomEnabled: true,
                title: { text: unitLabel },
                max: selectedYAxis === 'percentage' ? 100 : undefined,
                min: 0,
            },
            tooltip:
                selectedAxis === 'date' || selectedAxis === 'deltas'
                    ? {
                          enabled: true,
                          shared: series.length <= 10,
                          valueDecimals: 2,
                          pointFormat:
                              (selectedGroupBy === 'none'
                                  ? ''
                                  : '{series.name} - ') +
                              '<b>{point.y} ' +
                              (selectedYAxis === 'percentage'
                                  ? '%'
                                  : t('html.label.players')) +
                              '</b><br>',
                      }
                    : {
                          enabled: true,
                          shared: series.length <= 10,
                          valueDecimals: 2,
                          headerFormat: '{point.x} ' + windowName + '<br>',
                          pointFormat:
                              (selectedGroupBy === 'none'
                                  ? ''
                                  : '{series.name} - ') +
                              '<b>{point.y} ' +
                              (selectedYAxis === 'percentage'
                                  ? '%'
                                  : t('html.label.players')) +
                              '</b><br>',
                      },
            series: series,
        });
    }, [
        t,
        nightModeEnabled,
        series,
        selectedGroupBy,
        axisOptions,
        selectedAxis,
        windowOptions,
        selectedWindow,
        selectedYAxis,
    ]);

    if (loadingError) return <ErrorViewCard error={loadingError} />;
    if (joinAddressLoadingError)
        return <ErrorViewCard error={joinAddressLoadingError} />;
    if (!data || !joinAddressData) return <CardLoader />;

    return (
        <Card>
            <CardHeader
                icon={faUsersViewfinder}
                color={'retention'}
                label={t('html.label.playerRetention')}>
                <button className={'float-end'} onClick={openHelp}>
                    <Fa className={'col-help-icon'} icon={faQuestionCircle} />
                </button>
            </CardHeader>
            <ExtendableCardBody
                id={
                    'card-body-' +
                    (identifier ? 'server-' : 'network-') +
                    'player-retention'
                }>
                <Row>
                    <Col>
                        <label>{t('html.label.retention.timeStep')}</label>
                        <BasicDropdown
                            selected={selectedWindow}
                            options={windowOptions}
                            onChange={setSelectedWindow}
                        />
                    </Col>
                    <Col>
                        <label>
                            {t('html.label.retention.playersRegisteredInTime')}
                        </label>
                        <BasicDropdown
                            selected={selectedGroup}
                            options={groupOptions}
                            onChange={setSelectedGroup}
                        />
                    </Col>
                    <Col>
                        <label>{t('html.label.retention.groupByTime')}</label>
                        <BasicDropdown
                            selected={selectedGroupBy}
                            options={groupByOptions}
                            onChange={setSelectedGroupBy}
                        />
                    </Col>
                    <Col>
                        <label>{t('html.label.xAxis')}</label>
                        <BasicDropdown
                            selected={selectedAxis}
                            options={axisOptions}
                            onChange={setSelectedAxis}
                        />
                    </Col>
                    <Col>
                        <label>{t('html.label.yAxis')}</label>
                        <BasicDropdown
                            selected={selectedYAxis}
                            options={yAxisOptions}
                            onChange={setSelectedYAxis}
                        />
                    </Col>
                </Row>
                <hr />
                {seriesLoading && <ChartLoader />}
                {!seriesLoading &&
                    selectedAxis !== 'date' &&
                    selectedAxis !== 'deltas' && (
                        <FunctionPlotGraph
                            id={'retention-graph'}
                            options={graphOptions}
                            tall
                        />
                    )}
                {!seriesLoading &&
                    (selectedAxis === 'date' || selectedAxis === 'deltas') && (
                        <LineGraph
                            id={'retention-graph'}
                            options={graphOptions}
                            tall
                        />
                    )}
            </ExtendableCardBody>
        </Card>
    );
};

export default PlayerRetentionGraphCard;
