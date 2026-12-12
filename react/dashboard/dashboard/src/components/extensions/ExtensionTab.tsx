import React, { useEffect, useMemo } from 'react';
import {
    defaultElementOrder,
    ExtensionTab as DataType,
} from '../../dataHooks/model/extension/ExtensionData';
import { ExtensionValues } from './ExtensionValues';
import { ExtensionTables } from './ExtensionTables';
import { ExtensionLayoutWidths } from '../../dataHooks/model/extension/ExtensionLayoutWidths';
import { optimizeCardOrder } from '../../util/optimizeCardOrder';
import Masonry from 'masonry-layout';
import { ExtensionGraphs } from './ExtensionGraphs';
import { Row } from 'react-bootstrap';
import { randomUuid } from '../../util/uuid';
import { ExtensionStatistics } from './ExtensionStatistics';
import { ExtensionFlags } from './ExtensionFlags';
import { ExtensionGroupsTable } from './ExtensionGroupsTable';

type Props = {
    tab: DataType;
    widths?: ExtensionLayoutWidths;
    groupName?: string;
    pluginName: string;
};

export const ExtensionTab = ({
    tab,
    widths,
    groupName,
    pluginName,
}: Props) => {
    const uuid = useMemo(randomUuid, []);
    const elementOrder = tab.tabInformation.elementOrder || defaultElementOrder;

    const ordered = widths
        ? optimizeCardOrder(
              elementOrder
                  .filter((e) => widths[e])
                  .map((e) => ({
                      element: e,
                      widths: { cardWidth: widths[e] || 0 },
                  })),
          ).map((card) => card.element)
        : elementOrder;

    useEffect(() => {
        const masonryRow = document.getElementById('extension-tab-row');
        if (!masonryRow) return;

        if (!('data' in Masonry)) return;
        if (typeof Masonry.data !== 'function') return;
        let masonry = Masonry.data(masonryRow);
        if (!masonry) {
            masonry = new Masonry(masonryRow, {
                percentPosition: true,
                itemSelector: '.extension-section-wrapper-' + uuid,
                columnWidth: 1 / 3,
            });
        }
        return () => {
            if (masonry.element) masonry.destroy();
        };
    }, [tab]);

    return (
        <Row id='extension-tab-row'>
            {ordered.map((type) => {
                switch (type) {
                    case 'GRAPH':
                        return (
                            <ExtensionGraphs
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.GRAPH || 12}
                                groupName={groupName}
                            />
                        );
                    case 'GROUPS':
                        return (
                            <ExtensionGroupsTable
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.GROUPS || 12}
                                pluginName={pluginName}
                            />
                        );
                    case 'STATISTICS':
                        return (
                            <ExtensionStatistics
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.STATISTICS || 12}
                            />
                        );
                    case 'FLAGS':
                        return (
                            <ExtensionFlags
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.FLAGS || 12}
                            />
                        );
                    case 'VALUES':
                        return (
                            <ExtensionValues
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.VALUES || 12}
                            />
                        );
                    case 'TABLE':
                        return (
                            <ExtensionTables
                                key={type}
                                uuid={uuid}
                                tab={tab}
                                width={widths?.TABLE || 12}
                            />
                        );
                    default:
                        return null;
                }
            })}
        </Row>
    );
};
